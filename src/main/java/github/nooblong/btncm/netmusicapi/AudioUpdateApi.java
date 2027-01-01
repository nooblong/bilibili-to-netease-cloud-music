package github.nooblong.btncm.netmusicapi;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.fasterxml.jackson.databind.node.ArrayNode;
import com.fasterxml.jackson.databind.node.ObjectNode;

import java.util.Map;
import java.util.UUID;

/**
 * 更新声音：固定 eapi，固定 autoPublish/autoPublishText/composedSongs/publishTime/orderNo
 */
final class AudioUpdateApi {

    private static final String URL = "/api/voice/workbench/voice/update";
    private static final String DEFAULT_NAME = "空白的名称";
    private static final String DEFAULT_DESCRIPTION = "upload by github.com/nooblong/bilibili-to-netease-cloud-music";

    private AudioUpdateApi() {
    }

    static JsonNode request(NeteaseHttp http, String name, String description, String voiceListId,
                            String coverImgId, String docId, String categoryId, String secondCategoryId,
                            String privacy, Map<String, String> cookies) {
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

        ArrayNode arrayNode = mapper.createArrayNode().add(voice);
        ObjectNode params = http.newParams();
        params.put("voiceData", arrayNode.toString());
        params.put("dupkey", UUID.randomUUID().toString().replaceAll("\"\"", "\""));
        return http.request("eapi", URL, params, null, cookies);
    }
}
