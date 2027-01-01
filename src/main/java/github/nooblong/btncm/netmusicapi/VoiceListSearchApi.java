package github.nooblong.btncm.netmusicapi;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.node.ObjectNode;

import java.util.Map;

/**
 * 搜索播客：固定 fee=-1，eapi
 */
final class VoiceListSearchApi {

    private static final String URL = "/api/voice/workbench/voicelist/search";

    private VoiceListSearchApi() {
    }

    static JsonNode request(NeteaseHttp http, String podcastName, int limit, int offset, Map<String, String> cookies) {
        ObjectNode params = http.newParams();
        params.put("fee", "-1");
        params.put("limit", String.valueOf(limit));
        params.put("offset", String.valueOf(offset));
        params.put("podcastName", podcastName == null ? "" : podcastName);
        return http.request("eapi", URL, params, null, cookies);
    }
}
