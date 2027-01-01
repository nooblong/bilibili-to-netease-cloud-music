package github.nooblong.btncm.netmusicapi;

import com.fasterxml.jackson.databind.JsonNode;

import java.util.Map;

/**
 * 登录状态：固定 weapi，路径 /api/w/nuser/account/get
 */
final class LoginStatusApi {

    private static final String URL = "/api/w/nuser/account/get";

    private LoginStatusApi() {
    }

    static JsonNode request(NeteaseHttp http, Map<String, String> cookies) {
        return http.request("weapi", URL, http.newParams(), null, cookies);
    }
}
