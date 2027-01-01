package github.nooblong.btncm.netmusicapi;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.fasterxml.jackson.databind.node.ArrayNode;
import com.fasterxml.jackson.databind.node.ObjectNode;
import okhttp3.MediaType;
import okhttp3.Request;
import okhttp3.RequestBody;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.w3c.dom.Document;
import org.w3c.dom.NodeList;

import java.io.ByteArrayInputStream;
import java.io.IOException;
import java.io.InputStream;
import java.nio.ByteBuffer;
import java.nio.channels.Channels;
import java.nio.channels.ReadableByteChannel;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.Map;
import java.util.UUID;

/**
 * 音频上传：固定流程 alloc -> NOS 分片上传 -> preCheck -> submit
 */
final class AudioUploadApi {

    private static final Logger log = LoggerFactory.getLogger(AudioUploadApi.class);

    private static final String NOS_AUDIO_HOST = "https://ymusic.nos-hz.163yun.com/";
    private static final String ALLOC_URL = "/api/nos/token/alloc";
    private static final String PRE_CHECK_URL = "/api/voice/workbench/voice/batch/upload/preCheck";
    private static final String SUBMIT_URL = "/api/voice/workbench/voice/batch/upload/v2";
    private static final int CHUNK_SIZE = 10 * 1024 * 1024;
    private static final int MAX_RETRY = 3;
    private static final String DEFAULT_NAME = "空白的名称";
    private static final String DEFAULT_DESCRIPTION = "upload by github.com/nooblong/bilibili-to-netease-cloud-music";

    private AudioUploadApi() {
    }

    static String upload(NeteaseHttp http, String ext, String uploadName, Path path, String voiceListId,
                         String coverImgId, String categoryId, String secondCategoryId,
                         String description, String privacy, Map<String, String> cookies) {
        String fileName = UUID.randomUUID().toString().substring(0, 10) + uploadName;

        JsonNode alloc = alloc(http, ext, fileName, cookies);
        log.info("audioUploadAlloc: ok");
        String docId = alloc.get("result").get("docId").asText();
        String objectKey = alloc.get("result").get("objectKey").asText();
        String token = alloc.get("result").get("token").asText();

        String uploadId = uploadFirst(http, token, objectKey);
        log.info("audioUploadFirst: ok");

        ArrayNode uploadResult;
        try (InputStream inputStream = Files.newInputStream(path)) {
            uploadResult = uploadSecond(http, token, objectKey, uploadId, inputStream);
        } catch (IOException e) {
            throw new RuntimeException(e);
        }
        log.info("audioUploadSecond: ok");

        uploadThird(http, token, objectKey, uploadId, uploadResult);
        log.info("audioUploadThird: ok");

        JsonNode preCheck = preCheck(http, token, uploadName, docId, voiceListId, coverImgId,
                categoryId, secondCategoryId, privacy, description, cookies);
        if (preCheck.path("code").asInt() != 200) {
            throw new RuntimeException("声音发布失败: " + preCheck.path("message").asText());
        }
        log.info("audioPreCheck: ok");

        JsonNode submit = submit(http, token, uploadName, docId, voiceListId, coverImgId,
                categoryId, secondCategoryId, privacy, description, cookies);
        if (submit.path("code").asInt() != 200) {
            throw new RuntimeException("声音发布失败: " + submit.path("message").asText());
        }
        JsonNode result = submit.get("data");
        log.info("result: ok");
        return result.get(0).asText();
    }

    private static JsonNode alloc(NeteaseHttp http, String ext, String fileName, Map<String, String> cookies) {
        ObjectNode params = http.newParams();
        params.put("bucket", "ymusic");
        params.put("ext", ext);
        params.put("filename", fileName);
        params.put("local", false);
        params.put("nos_product", 0);
        params.put("type", "other");
        JsonNode response = http.request("weapi", ALLOC_URL, params, null, cookies);
        if (response == null || response.path("code").asInt() != 200) {
            throw new RuntimeException("allocated错误");
        }
        return response;
    }

    private static String uploadFirst(NeteaseHttp http, String token, String objectKey) {
        requireNotNull(token, "token");
        requireNotNull(objectKey, "objectKey");
        String encodedObjectKey = objectKey.replace("/", "%2F");
        Map<String, String> headers = new LinkedHashMap<>();
        headers.put("x-nos-token", token);
        headers.put("X-Nos-Meta-Content-Type", "audio/mpeg");
        Request request = new Request.Builder()
                .url(NOS_AUDIO_HOST + encodedObjectKey + "?uploads")
                .headers(NeteaseHttp.justAddHeaders(headers))
                .post(RequestBody.create(new byte[0], MediaType.parse("audio/mpeg")))
                .build();
        Document xmlResponse = http.getXmlResponse(request);
        NodeList uploadIds = xmlResponse.getElementsByTagName("UploadId");
        if (uploadIds.getLength() == 0) {
            throw new RuntimeException("post upload错误");
        }
        return uploadIds.item(0).getTextContent();
    }

    private static ArrayNode uploadSecond(NeteaseHttp http, String token, String objectKey, String uploadId,
                                          InputStream dataInputStream) {
        requireNotNull(token, "token");
        requireNotNull(objectKey, "objectKey");
        requireNotNull(uploadId, "uploadId");
        requireNotNull(dataInputStream, "dataInputStream");

        String encodedObjectKey = objectKey.replace("/", "%2F");
        byte[] buffer = new byte[CHUNK_SIZE];
        log.info(">>> 开始上传");
        ObjectMapper mapper = NeteaseHttp.MAPPER;
        ArrayNode responseArray = mapper.createArrayNode();
        Map<String, String> headers = new LinkedHashMap<>();
        headers.put("x-nos-token", token);
        headers.put("Content-Type", "audio/mpeg");

        try (ReadableByteChannel sourceChannel = Channels.newChannel(dataInputStream)) {
            int partNum = 1;
            int bytesRead;
            while ((bytesRead = sourceChannel.read(ByteBuffer.wrap(buffer))) > 0) {
                ByteArrayInputStream byteArrayInputStream = new ByteArrayInputStream(buffer, 0, bytesRead);
                boolean success = false;
                int retry = 0;
                while (!success) {
                    try {
                        Request chunkRequest = new Request.Builder()
                                .url(NOS_AUDIO_HOST + encodedObjectKey
                                        + "?partNumber=" + partNum
                                        + "&uploadId=" + uploadId)
                                .headers(NeteaseHttp.justAddHeaders(headers))
                                .method("PUT", NeteaseHttp.createRequestBody(MediaType.parse("audio/mpeg"),
                                        byteArrayInputStream, bytesRead))
                                .build();
                        responseArray.add(http.getJsonResponseWithHeader(chunkRequest));
                        log.info(">>> 上传分片 #{} 成功，{} b", partNum, bytesRead);
                        success = true;
                    } catch (Exception e) {
                        retry++;
                        if (retry < MAX_RETRY) {
                            log.warn("上传分片 #{} 失败，重试中({}/{})...", partNum, retry, MAX_RETRY);
                            byteArrayInputStream.reset();
                        } else {
                            log.error("上传分片 #{} 多次失败，终止上传。", partNum);
                            throw new RuntimeException("上传失败", e);
                        }
                    }
                }
                partNum++;
            }
            log.info(">>> 上传结束");
        } catch (IOException e) {
            throw new RuntimeException("读取上传数据失败", e);
        }

        if (responseArray.isEmpty()) {
            throw new RuntimeException("上传结果为空");
        }
        return responseArray;
    }

    private static void uploadThird(NeteaseHttp http, String token, String objectKey, String uploadId,
                                    ArrayNode uploadResult) {
        requireNotNull(token, "token");
        requireNotNull(uploadResult, "uploadResult");
        requireNotNull(objectKey, "objectKey");
        requireNotNull(uploadId, "uploadId");

        StringBuilder sb = new StringBuilder();
        int i = 1;
        for (JsonNode jsonNode : uploadResult) {
            sb.append("<Part>")
                    .append("<PartNumber>")
                    .append(i++)
                    .append("</PartNumber>")
                    .append("<ETag>")
                    .append(jsonNode.get("etag").asText())
                    .append("</ETag>")
                    .append("</Part>");
        }

        Map<String, String> xmlHeader = new HashMap<>();
        xmlHeader.put("X-Nos-Meta-Content-Type", "audio/mpeg");
        xmlHeader.put("x-nos-token", token);
        xmlHeader.put("Content-Type", "text/plain;charset=UTF-8");
        String body = "<CompleteMultipartUpload>\n  " + sb + "   \n     </CompleteMultipartUpload>";
        http.getStringResponse(NeteaseHttp.post(body, "text/plain; charset=utf-8",
                NOS_AUDIO_HOST + objectKey.replace("/", "%2F") + "?uploadId=" + uploadId,
                xmlHeader, "post"));
    }

    private static JsonNode preCheck(NeteaseHttp http, String token, String name, String docId,
                                     String voiceListId, String coverImgId, String categoryId,
                                     String secondCategoryId, String privacy, String description,
                                     Map<String, String> cookies) {
        return voiceBatchRequest(http, token, PRE_CHECK_URL, name, docId, voiceListId, coverImgId,
                categoryId, secondCategoryId, privacy, description, cookies);
    }

    private static JsonNode submit(NeteaseHttp http, String token, String name, String docId,
                                   String voiceListId, String coverImgId, String categoryId,
                                   String secondCategoryId, String privacy, String description,
                                   Map<String, String> cookies) {
        return voiceBatchRequest(http, token, SUBMIT_URL, name, docId, voiceListId, coverImgId,
                categoryId, secondCategoryId, privacy, description, cookies);
    }

    private static JsonNode voiceBatchRequest(NeteaseHttp http, String token, String url, String name,
                                              String docId, String voiceListId, String coverImgId,
                                              String categoryId, String secondCategoryId, String privacy,
                                              String description, Map<String, String> cookies) {
        ObjectMapper mapper = NeteaseHttp.MAPPER;
        ObjectNode voice = mapper.createObjectNode();
        voice.put("name", name != null ? name : DEFAULT_NAME);
        voice.put("autoPublish", false);
        voice.put("autoPublishText", "");
        voice.put("description", description != null ? description : DEFAULT_DESCRIPTION);
        voice.put("voiceListId", voiceListId);
        voice.put("coverImgId", coverImgId);
        voice.put("dfsId", docId);
        voice.put("categoryId", categoryId);
        voice.put("secondCategoryId", secondCategoryId);
        voice.set("composedSongs", mapper.createArrayNode());
        voice.put("privacy", privacy);
        voice.put("publishTime", "0");
        voice.put("orderNo", "1");

        ObjectNode params = http.newParams();
        params.put("dupkey", UUID.randomUUID().toString().replaceAll("\"\"", "\""));
        params.put("voiceData", mapper.createArrayNode().add(voice).toString());

        Map<String, String> headers = new LinkedHashMap<>();
        headers.put("x-nos-token", token);
        return http.request("eapi", url, params, headers, cookies);
    }

    private static void requireNotNull(Object value, String name) {
        if (value == null) {
            throw new IllegalArgumentException("AudioUpload 缺少参数: " + name);
        }
    }
}
