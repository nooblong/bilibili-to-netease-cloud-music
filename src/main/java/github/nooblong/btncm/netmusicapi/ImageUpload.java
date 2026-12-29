package github.nooblong.btncm.netmusicapi;

import cn.hutool.core.util.StrUtil;
import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.node.ObjectNode;
import github.nooblong.btncm.utils.OkUtil;
import lombok.extern.slf4j.Slf4j;
import okhttp3.MediaType;
import okhttp3.Request;

import java.io.FileInputStream;
import java.io.IOException;
import java.io.InputStream;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.Paths;
import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.Map;

/**
 * 图片上传相关接口：合并原 imageUploadAlloc / imageUploadFirst / imageUploadSecond。
 */
@Slf4j
public class ImageUpload {

    private static final String IMAGE_UPLOAD_HOST = "https://nosup-hz1.127.net/yyimgs/";
    private static final String CROP_URL = "https://music.163.com/upload/img/op";

    private final NetMusicApi api;

    public ImageUpload(NetMusicApi api) {
        this.api = api;
    }

    /**
     * 按 UploadJob#transImage 的流程完成封面上传与裁剪，返回裁剪后的图片 id
     */
    public String upload(NetMusicContext context, String imagePath, String imgX, String imgY, String size) {
        String finalImgX = imgX == null ? "0" : imgX;
        String finalImgY = imgY == null ? "0" : imgY;
        String finalSize = size == null ? "600" : size;

        JsonNode alloc = alloc(context);
        String docId = alloc.get("result").get("docId").asText();
        String objectKey = alloc.get("result").get("objectKey").asText();
        String token = alloc.get("result").get("token").asText();

        uploadFile(context, token, objectKey, imagePath);
        JsonNode crop = crop(context, docId, finalImgX, finalImgY, finalSize);
        return crop.get("id").asText();
    }

    public JsonNode alloc(NetMusicContext context) {
        return api.execute(new AllocModule(), Collections.emptyMap(), context);
    }

    public void uploadFile(NetMusicContext context, String token, String objectKey, String imagePath) {
        String encodedObjectKey = objectKey.replace("/", "%2F");
        Map<String, String> headers = new LinkedHashMap<>();
        headers.put("x-nos-token", token);
        headers.put("Content-Type", "image/jpeg");

        Path path = Paths.get(imagePath);
        try (InputStream inputStream = new FileInputStream(path.toFile())) {
            Request request = new Request.Builder()
                    .url(IMAGE_UPLOAD_HOST + encodedObjectKey + "?offset=0&complete=true&version=1.0")
                    .headers(OkUtil.justAddHeaders(headers))
                    .post(OkUtil.createRequestBody(MediaType.parse("image/jpeg"),
                            inputStream, Files.size(path)))
                    .build();
            OkUtil.getJsonResponse(request, context.getClient());
        } catch (IOException e) {
            throw new RuntimeException(e);
        }
    }

    public JsonNode crop(NetMusicContext context, String docId, String imgX, String imgY, String size) {
        String url = CROP_URL + "?id=" + docId
                + "&op=" + imgX + "y" + imgY + "y" + size + "y" + size;
        Request.Builder builder = new Request.Builder().url(url);
        String cookieHeader = buildCookieHeader(context.getCookies());
        if (StrUtil.isNotBlank(cookieHeader)) {
            builder.header("Cookie", cookieHeader);
        }
        JsonNode imgResponse = OkUtil.getJsonResponse(builder.get().build(), context.getClient());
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

    /**
     * 原 ImageUploadAlloc
     */
    private static final class AllocModule extends SimpleWeApiModule {
        @Override
        public void genParams(ObjectNode node, Map<String, Object> queryMap) {
            node.put("bucket", "yyimgs");
            node.put("ext", "temp");
            node.put("filename", "temp");
            node.put("local", false);
            node.put("nos_product", 0);
            node.put("return_body", "{\"code\":200,\"size\":\"$(ObjectSize)\"}");
            node.put("type", "image");
        }

        @Override
        public void postProcess(JsonNode response) {
            assert response != null;
            if (!(response.get("code").asInt() == 200)) {
                throw new RuntimeException("allocated错误");
            }
        }

        @Override
        public String getUrl() {
            return "/api/nos/token/alloc";
        }
    }
}
