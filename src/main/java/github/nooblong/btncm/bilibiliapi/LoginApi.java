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
}
