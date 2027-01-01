package github.nooblong.btncm.netmusicapi;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.node.ObjectNode;

import java.util.Map;

/**
 * 获取登录二维码 key：固定 type=3，eapi
 */
final class LoginQrKeyApi {

    private static final String URL = "/api/login/qrcode/unikey";

    private LoginQrKeyApi() {
    }

    static JsonNode request(NeteaseHttp http, Map<String, String> cookies) {
        ObjectNode params = http.newParams();
        params.put("type", 3);
        JsonNode response = http.request("eapi", URL, params, null, cookies);
        if (response != null && response.isObject() && response.has("unikey")) {
            ((ObjectNode) response).put("unikey", response.get("unikey").asText().replaceAll("\"", ""));
        }
        return response;
    }
}
