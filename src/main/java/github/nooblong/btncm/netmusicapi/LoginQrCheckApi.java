package github.nooblong.btncm.netmusicapi;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.node.ObjectNode;
import okhttp3.Cookie;

import java.util.List;
import java.util.Map;
import java.util.function.Consumer;

/**
 * 轮询扫码状态：固定 type=3，eapi；登录成功（code=803）时通过回调返回响应 Cookie
 */
final class LoginQrCheckApi {

    private static final String URL = "/api/login/qrcode/client/login";

    private LoginQrCheckApi() {
    }

    static JsonNode request(NeteaseHttp http, String key, Map<String, String> cookies,
                            Consumer<List<Cookie>> onLoginSuccess) {
        ObjectNode params = http.newParams();
        params.put("key", key);
        params.put("type", 3);
        NeteaseResponse response = http.requestWithCookies("eapi", URL, params, null, cookies);
        JsonNode result = response.body();
        if (result.path("code").asInt(-1) == 803 && onLoginSuccess != null) {
            onLoginSuccess.accept(response.cookies());
        }
        return result;
    }
}
