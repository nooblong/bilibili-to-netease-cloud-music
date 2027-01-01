package github.nooblong.btncm.netmusicapi;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.node.ObjectNode;

import java.util.Map;

/**
 * 获取播客详情：固定 eapi
 */
final class VoiceListDetailApi {

    private static final String URL = "/api/voice/workbench/voicelist/detail";

    private VoiceListDetailApi() {
    }

    static JsonNode request(NeteaseHttp http, String voiceListId, Map<String, String> cookies) {
        ObjectNode params = http.newParams();
        params.put("id", voiceListId);
        return http.request("eapi", URL, params, null, cookies);
    }
}
