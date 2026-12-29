package github.nooblong.btncm.bilibiliapi;

import com.fasterxml.jackson.databind.JsonNode;

import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.Map;

/**
 * 移植自 bilibili_api.login_v2.QrCodeLogin（WEB 端）
 */
public class LoginApi {
    private static final String API_GENERATE = "https://passport.bilibili.com/x/passport-login/web/qrcode/generate?source=main-fe-header";
    private static final String API_POLL = "https://passport.bilibili.com/x/passport-login/web/qrcode/poll";

    private final BilibiliApi api;

    public LoginApi(BilibiliApi api) {
        this.api = api;
    }

    /**
     * 对应 QrCodeLogin.generate_qrcode()
     */
    public JsonNode generateQrcode() {
        return api.getData(API_GENERATE, Collections.emptyMap(), new Credential(), false, false, false, false);
    }

    /**
     * 对应 QrCodeLogin.check_state(key)
     */
    public JsonNode checkState(String key) {
        Map<String, Object> params = new LinkedHashMap<>();
        params.put("qrcode_key", key);
        return api.getData(API_POLL, params, new Credential(), false, false, false, false);
    }

    /**
     * 轮询扫码状态，返回完整响应（保留 Set-Cookie 头）。
     * 2026 年 B 站扫码登录改版后，登录成功的 SESSDATA 等 Cookie 改由 Set-Cookie 下发。
     */
    public BilibiliHttpResponse checkStateRaw(String key) {
        Map<String, Object> params = new LinkedHashMap<>();
        params.put("qrcode_key", key);
        Map<String, String> cookies = api.buildCookies(new Credential());
        return api.getWithCookies(API_POLL, params, cookies, null);
    }

    /**
     * 访问登录成功返回的 crossDomain 链接（不跟随重定向），用于读取 302 响应上的 Set-Cookie。
     */
    public BilibiliHttpResponse followCrossDomain(String url) {
        return followCrossDomain(url, Collections.emptyMap());
    }

    public BilibiliHttpResponse followCrossDomain(String url, Map<String, String> cookies) {
        return api.getWithCookiesNoRedirect(url, Collections.emptyMap(), cookies,
                Collections.singletonMap("Referer", "https://www.bilibili.com/"));
    }
}
