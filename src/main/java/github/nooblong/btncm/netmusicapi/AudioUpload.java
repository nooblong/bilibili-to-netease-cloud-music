package github.nooblong.btncm.netmusicapi;

import cn.hutool.core.util.XmlUtil;
import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.fasterxml.jackson.databind.node.ArrayNode;
import com.fasterxml.jackson.databind.node.ObjectNode;
import github.nooblong.btncm.utils.OkUtil;
import lombok.extern.slf4j.Slf4j;
import okhttp3.MediaType;
import okhttp3.Request;
import okhttp3.RequestBody;
import org.springframework.util.Assert;
import org.w3c.dom.Document;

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
 * 音频上传相关接口：合并原 audioUploadAlloc / audioUploadFirst / audioUploadSecond /
 * audioUploadThird / audioPreCheck / audioSubmit。
 */
@Slf4j
public class AudioUpload {

    private static final String NOS_AUDIO_HOST = "https://ymusic.nos-hz.163yun.com/";
    private static final int CHUNK_SIZE = 10 * 1024 * 1024; // 10MB，与 netease-js-api 一致
    private static final int MAX_RETRY = 3;
    private static final String DEFAULT_NAME = "空白的名称";
    private static final String DEFAULT_DESCRIPTION = "upload by github.com/nooblong/bilibili-to-netease-cloud-music";

    private final NetMusicApi api;

    public AudioUpload(NetMusicApi api) {
        this.api = api;
    }

    /**
     * 按 UploadJob#doUpload 的流程完成一次音频上传，返回网易云声音 id
     */
    public String upload(NetMusicContext context, String ext, String uploadName, Path path,
                         String voiceListId, String coverImgId, String categoryId,
                         String secondCategoryId, String description, String privacy,
                         Long uploadDetailId) {
        String fileName = UUID.randomUUID().toString().substring(0, 10) + uploadName;

        JsonNode alloc = alloc(context, ext, fileName);
        log.info("audioUploadAlloc: ok");
        String docId = alloc.get("result").get("docId").asText();
        String objectKey = alloc.get("result").get("objectKey").asText();
        String token = alloc.get("result").get("token").asText();

        JsonNode first = uploadFirst(context, token, objectKey, docId);
        log.info("audioUploadFirst: ok");
        String uploadId = first.get("uploadId").asText();

        ArrayNode uploadResult;
        try (InputStream inputStream = Files.newInputStream(path)) {
            uploadResult = uploadSecond(context, token, objectKey, uploadId, inputStream, uploadDetailId);
        } catch (IOException e) {
            throw new RuntimeException(e);
        }
        log.info("audioUploadSecond: ok");

        uploadThird(context, token, objectKey, uploadId, uploadResult);
        log.info("audioUploadThird: ok");

        JsonNode preCheck = preCheck(context, token, uploadName, docId, voiceListId, coverImgId,
                categoryId, secondCategoryId, privacy, description);
        Assert.isTrue(preCheck.get("code").asInt() == 200, "声音发布失败: " + preCheck.get("message").asText());
        log.info("audioPreCheck: ok");

        JsonNode submit = submit(context, token, uploadName, docId, voiceListId, coverImgId,
                categoryId, secondCategoryId, privacy, description);
        Assert.isTrue(submit.get("code").asInt() == 200, "声音发布失败: " + preCheck.get("message").asText());
        ArrayNode result = (ArrayNode) submit.get("data");
        log.info("result: ok");
        return result.get(0).asText();
    }

    public JsonNode alloc(NetMusicContext context, String ext, String fileName) {
        Map<String, Object> queryMap = new LinkedHashMap<>();
        queryMap.put("ext", ext);
        queryMap.put("fileName", fileName);
        return api.execute(new AllocModule(), queryMap, context);
    }

    public JsonNode uploadFirst(NetMusicContext context, String token, String objectKey, String docId) {
        Assert.notNull(token, "AudioUploadFirst缺少参数token");
        Assert.notNull(objectKey, "AudioUploadFirst缺少参数objectKey");
        String encodedObjectKey = objectKey.replace("/", "%2F");
        Map<String, String> headers = new LinkedHashMap<>();
        headers.put("x-nos-token", token);
        headers.put("X-Nos-Meta-Content-Type", "audio/mpeg");
        Request request = new Request.Builder()
                .url(NOS_AUDIO_HOST + encodedObjectKey + "?uploads")
                .headers(OkUtil.justAddHeaders(headers))
                .post(RequestBody.create(new byte[0], MediaType.parse("audio/mpeg")))
                .build();
        Document xmlResponse = OkUtil.getXmlResponse(request, context.getClient());
        if (xmlResponse == null) {
            throw new RuntimeException("post upload错误");
        }
        org.w3c.dom.NodeList uploadIds = XmlUtil.getRootElement(xmlResponse).getElementsByTagName("UploadId");
        if (uploadIds.getLength() == 0) {
            throw new RuntimeException("post upload错误");
        }
        String uploadId = uploadIds.item(0).getTextContent();
        return api.getObjectMapper().createObjectNode().put("uploadId", uploadId);
    }

    public ArrayNode uploadSecond(NetMusicContext context, String token, String objectKey, String uploadId,
                                  InputStream dataInputStream, Long uploadDetailId) {
        Assert.notNull(token, "AudioUploadSecond缺少参数");
        Assert.notNull(objectKey, "AudioUploadSecond缺少参数");
        Assert.notNull(uploadId, "AudioUploadSecond缺少参数");
        Assert.notNull(dataInputStream, "AudioUploadSecond缺少参数");
        Assert.notNull(uploadDetailId, "AudioUploadSecond缺少参数uploadDetailId");

        String encodedObjectKey = objectKey.replace("/", "%2F");
        byte[] buffer = new byte[CHUNK_SIZE];
        log.info(">>> 开始上传");
        ArrayNode responseArray = api.getObjectMapper().createArrayNode();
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
                                .headers(OkUtil.justAddHeaders(headers))
                                .method("PUT", OkUtil.createRequestBody(MediaType.parse("audio/mpeg"),
                                        byteArrayInputStream, bytesRead))
                                .build();
                        JsonNode responseWithHeader = OkUtil.getJsonResponseWithHeader(chunkRequest, context.getClient());
                        responseArray.add(responseWithHeader);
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

    public JsonNode uploadThird(NetMusicContext context, String token, String objectKey, String uploadId,
                                ArrayNode uploadResult) {
        Assert.notNull(token, "AudioUploadThird缺少参数");
        Assert.notNull(uploadResult, "AudioUploadThird缺少参数");
        Assert.notNull(objectKey, "AudioUploadThird缺少参数");
        Assert.notNull(uploadId, "AudioUploadThird缺少参数");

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
        OkUtil.getStringResponse(OkUtil.post(body, "text/plain; charset=utf-8",
                NOS_AUDIO_HOST + objectKey.replace("/", "%2F") + "?uploadId=" + uploadId,
                xmlHeader, "post"), context.getClient());
        return api.getObjectMapper().createObjectNode();
    }

    public JsonNode preCheck(NetMusicContext context, String token, String name, String docId,
                             String voiceListId, String coverImgId, String categoryId,
                             String secondCategoryId, String privacy, String description) {
        return api.execute(new PreCheckModule(token),
                buildVoiceQueryMap(token, name, docId, voiceListId, coverImgId,
                        categoryId, secondCategoryId, privacy, description), context);
    }

    public JsonNode submit(NetMusicContext context, String token, String name, String docId,
                           String voiceListId, String coverImgId, String categoryId,
                           String secondCategoryId, String privacy, String description) {
        return api.execute(new SubmitModule(token),
                buildVoiceQueryMap(token, name, docId, voiceListId, coverImgId,
                        categoryId, secondCategoryId, privacy, description), context);
    }

    private static Map<String, Object> buildVoiceQueryMap(String token, String name, String docId,
                                                          String voiceListId, String coverImgId,
                                                          String categoryId, String secondCategoryId,
                                                          String privacy, String description) {
        Map<String, Object> queryMap = new LinkedHashMap<>();
        queryMap.put("token", token);
        queryMap.put("name", name);
        queryMap.put("docId", docId);
        queryMap.put("voiceListId", voiceListId);
        queryMap.put("coverImgId", coverImgId);
        queryMap.put("categoryId", categoryId);
        queryMap.put("secondCategoryId", secondCategoryId);
        queryMap.put("privacy", privacy);
        queryMap.put("description", description);
        return queryMap;
    }

    /**
     * 原 AudioUploadAlloc
     */
    private static final class AllocModule extends SimpleWeApiModule {
        @Override
        public void genParams(ObjectNode node, Map<String, Object> queryMap) {
            node.put("bucket", "ymusic");
            node.put("ext", (String) queryMap.get("ext"));
            node.put("filename", (String) queryMap.get("fileName"));
            node.put("local", false);
            node.put("nos_product", 0);
            node.put("type", "other");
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

    /**
     * 原 AudioPreCheck / AudioSubmit 共用参数构建
     */
    private abstract static class VoiceBatchModule extends SimpleEApiModule {
        private final String token;

        VoiceBatchModule(String token) {
            this.token = token;
        }

        @Override
        public void genHeader(Map<String, String> headerMap) {
            headerMap.put("x-nos-token", token);
        }

        @Override
        public void genParams(ObjectNode node, Map<String, Object> queryMap) {
            ObjectMapper objectMapper = new ObjectMapper();
            ObjectNode objectNode = objectMapper.createObjectNode();
            objectNode.put("name", queryMap.get("name") != null ? (String) queryMap.get("name") : DEFAULT_NAME);
            objectNode.put("autoPublish", false);
            objectNode.put("autoPublishText", "");
            objectNode.put("description", queryMap.get("description") != null
                    ? (String) queryMap.get("description") : DEFAULT_DESCRIPTION);
            objectNode.put("voiceListId", (String) queryMap.get("voiceListId"));
            objectNode.put("coverImgId", (String) queryMap.get("coverImgId"));
            objectNode.put("dfsId", (String) queryMap.get("docId"));
            objectNode.put("categoryId", (String) queryMap.get("categoryId"));
            objectNode.put("secondCategoryId", (String) queryMap.get("secondCategoryId"));
            objectNode.set("composedSongs", objectMapper.createArrayNode());
            objectNode.put("privacy", (String) queryMap.get("privacy"));
            objectNode.put("publishTime", "0");
            objectNode.put("orderNo", "1");
            ArrayNode arrayNode = objectMapper.createArrayNode().add(objectNode);
            node.put("dupkey", UUID.randomUUID().toString().replaceAll("\"\"", "\""));
            node.put("voiceData", arrayNode.toString());
        }
    }

    private static final class PreCheckModule extends VoiceBatchModule {
        PreCheckModule(String token) {
            super(token);
        }

        @Override
        public String getUrl() {
            return "/api/voice/workbench/voice/batch/upload/preCheck";
        }
    }

    private static final class SubmitModule extends VoiceBatchModule {
        SubmitModule(String token) {
            super(token);
        }

        @Override
        public String getUrl() {
            return "/api/voice/workbench/voice/batch/upload/v2";
        }
    }
}
