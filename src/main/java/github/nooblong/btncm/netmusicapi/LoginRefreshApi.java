package github.nooblong.btncm.netmusicapi;

import com.fasterxml.jackson.databind.JsonNode;
import okhttp3.Cookie;

import java.util.List;
import java.util.Map;
import java.util.function.Consumer;

/**
 * 刷新登录 Cookie：固定 eapi；通过回调返回响应 Cookie
 */
final class LoginRefreshApi {

    private static final String URL = "/api/login/token/refresh";

    private LoginRefreshApi() {
    }

    static JsonNode request(NeteaseHttp http, Map<String, String> cookies, Consumer<List<Cookie>> onCookies) {
        NeteaseResponse response = http.requestWithCookies("eapi", URL, http.newParams(), null, cookies);
        if (onCookies != null) {
            onCookies.accept(response.cookies());
        }
        return response.body();
    }
}
