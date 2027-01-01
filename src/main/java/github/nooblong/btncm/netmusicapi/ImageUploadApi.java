package github.nooblong.btncm.netmusicapi;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.node.ObjectNode;
import okhttp3.MediaType;
import okhttp3.Request;

import java.io.FileInputStream;
import java.io.IOException;
import java.io.InputStream;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.Paths;
import java.util.LinkedHashMap;
import java.util.Map;

/**
 * 图片上传与裁剪：固定流程 alloc -> NOS 上传 -> 裁剪
 */
final class ImageUploadApi {

    private static final String IMAGE_UPLOAD_HOST = "https://nosup-hz1.127.net/yyimgs/";
    private static final String CROP_URL = "https://music.163.com/upload/img/op";
    private static final String ALLOC_URL = "/api/nos/token/alloc";

    private ImageUploadApi() {
    }

    static String upload(NeteaseHttp http, String imagePath, String imgX, String imgY, String size,
                         Map<String, String> cookies) {
        String finalImgX = imgX == null ? "0" : imgX;
        String finalImgY = imgY == null ? "0" : imgY;
        String finalSize = size == null ? "600" : size;

        JsonNode alloc = alloc(http, cookies);
        String docId = alloc.get("result").get("docId").asText();
        String objectKey = alloc.get("result").get("objectKey").asText();
        String token = alloc.get("result").get("token").asText();

        uploadFile(http, token, objectKey, imagePath);
        JsonNode crop = crop(http, docId, finalImgX, finalImgY, finalSize, cookies);
        return crop.get("id").asText();
    }

    private static JsonNode alloc(NeteaseHttp http, Map<String, String> cookies) {
        ObjectNode params = http.newParams();
        params.put("bucket", "yyimgs");
        params.put("ext", "temp");
        params.put("filename", "temp");
        params.put("local", false);
        params.put("nos_product", 0);
        params.put("return_body", "{\"code\":200,\"size\":\"$(ObjectSize)\"}");
        params.put("type", "image");
        JsonNode response = http.request("weapi", ALLOC_URL, params, null, cookies);
        if (response == null || response.path("code").asInt() != 200) {
            throw new RuntimeException("allocated错误");
        }
        return response;
    }

    private static void uploadFile(NeteaseHttp http, String token, String objectKey, String imagePath) {
        String encodedObjectKey = objectKey.replace("/", "%2F");
        Map<String, String> headers = new LinkedHashMap<>();
        headers.put("x-nos-token", token);
        headers.put("Content-Type", "image/jpeg");

        Path path = Paths.get(imagePath);
        try (InputStream inputStream = new FileInputStream(path.toFile())) {
            Request request = new Request.Builder()
                    .url(IMAGE_UPLOAD_HOST + encodedObjectKey + "?offset=0&complete=true&version=1.0")
                    .headers(NeteaseHttp.justAddHeaders(headers))
                    .post(NeteaseHttp.createRequestBody(MediaType.parse("image/jpeg"),
                            inputStream, Files.size(path)))
                    .build();
            http.getJsonResponse(request);
        } catch (IOException e) {
            throw new RuntimeException(e);
        }
    }

    private static JsonNode crop(NeteaseHttp http, String docId, String imgX, String imgY, String size,
                                 Map<String, String> cookies) {
        String url = CROP_URL + "?id=" + docId
                + "&op=" + imgX + "y" + imgY + "y" + size + "y" + size;
        Request.Builder builder = new Request.Builder().url(url);
        String cookieHeader = buildCookieHeader(cookies);
        if (!NeteaseHttp.isBlank(cookieHeader)) {
            builder.header("Cookie", cookieHeader);
        }
        JsonNode imgResponse = http.getJsonResponse(builder.get().build());
        if (imgResponse == null || imgResponse.path("code").asInt(-1) != 200) {
            throw new RuntimeException("裁剪错误");
        }
        return imgResponse;
    }

    private static String buildCookieHeader(Map<String, String> cookies) {
        if (cookies == null || cookies.isEmpty()) {
            return "";
        }
        StringBuilder sb = new StringBuilder();
        boolean first = true;
        for (Map.Entry<String, String> entry : cookies.entrySet()) {
            if (!first) {
                sb.append("; ");
            }
            first = false;
            sb.append(entry.getKey()).append('=').append(entry.getValue());
        }
        return sb.toString();
    }
}
