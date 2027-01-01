package github.nooblong.btncm.netmusicapi;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.node.ObjectNode;

import java.util.Map;

/**
 * 获取声音详情：固定 eapi
 */
final class VoiceDetailApi {

    private static final String URL = "/api/voice/workbench/voice/detail";

    private VoiceDetailApi() {
    }

    static JsonNode request(NeteaseHttp http, String id, Map<String, String> cookies) {
        ObjectNode params = http.newParams();
        params.put("id", id);
        return http.request("eapi", URL, params, null, cookies);
    }
}
