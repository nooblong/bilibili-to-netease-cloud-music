package github.nooblong.btncm.netmusicapi;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.node.ObjectNode;
import okhttp3.Cookie;

import java.nio.charset.StandardCharsets;
import java.util.Base64;
import java.util.List;
import java.util.Map;
import java.util.function.Consumer;

/**
 * 匿名注册：固定 weapi；内部生成 deviceId 并更新游客 token，响应 Cookie 通过回调返回
 */
final class RegisterAnonymousApi {

    private static final String URL = "/api/register/anonimous";

    private RegisterAnonymousApi() {
    }

    static JsonNode request(NeteaseHttp http, Map<String, String> cookies, Consumer<List<Cookie>> onCookies) {
        String deviceId = NeteaseHttp.generateDeviceId();
        NeteaseHttp.setGlobalDeviceId(deviceId);
        String encodedId = Base64.getEncoder().encodeToString(
                (deviceId + " " + NeteaseHttp.cloudmusicDllEncodeId(deviceId)).getBytes(StandardCharsets.UTF_8));

        ObjectNode params = http.newParams();
        params.put("username", encodedId);
        NeteaseResponse response = http.requestWithCookies("weapi", URL, params, null, cookies);
        for (Cookie cookie : response.cookies()) {
            if ("MUSIC_A".equals(cookie.name()) && !NeteaseHttp.isBlank(cookie.value())) {
                NeteaseHttp.setAnonymousToken(cookie.value());
            }
        }
        if (onCookies != null) {
            onCookies.accept(response.cookies());
        }
        return response.body();
    }
}
