package github.nooblong.btncm.bilibiliapi;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.node.ObjectNode;

import javax.crypto.Cipher;
import javax.crypto.spec.OAEPParameterSpec;
import javax.crypto.spec.PSource;
import java.nio.charset.StandardCharsets;
import java.security.KeyFactory;
import java.security.PublicKey;
import java.security.spec.MGF1ParameterSpec;
import java.security.spec.X509EncodedKeySpec;
import java.util.Base64;
import java.util.LinkedHashMap;
import java.util.Map;
import java.util.UUID;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/**
 * 移植自 bilibili_api.utils.network 中 Credential 的 check_refresh / refresh
 */
public class CredentialApi {
    private static final String API_CHECK_COOKIE = "https://passport.bilibili.com/x/passport-login/web/cookie/info";
    private static final String API_CORRESPOND = "https://www.bilibili.com/correspond/1/";
    private static final String API_REFRESH_COOKIE = "https://passport.bilibili.com/x/passport-login/web/cookie/refresh";
    private static final String API_CONFIRM_REFRESH = "https://passport.bilibili.com/x/passport-login/web/confirm/refresh";
    private static final String PUBLIC_KEY = "MIGfMA0GCSqGSIb3DQEBAQUAA4GNADCBiQKBgQDLgd2OAkcGVtoE3ThUREbio0Eg"
            + "Uc/prcajMKXvkCKFCWhJYJcLkcM2DKKcSeFpD/j6Boy538YXnR6VhcuUJOhH2x71"
            + "nzPjfdTcqMz7djHum0qSZA0AyCBDABUqCrfNgCiJ00Ra7GmRj+YCK1NJEuewlb40"
            + "JNrRuoEUXpabUzGB8QIDAQAB";
    private static final Pattern REFRESH_CSRF_PATTERN = Pattern.compile("<div id=\"1-name\">(.+?)</div>");

    private final BilibiliApi api;

    public CredentialApi(BilibiliApi api) {
        this.api = api;
    }

    /**
     * 对应 Credential.check_refresh()
     */
    public boolean checkRefresh(Credential credential) {
        Credential cred = credential != null ? credential : new Credential();
        cred.raiseForNoSessdata();
        JsonNode data = api.getData(API_CHECK_COOKIE, new LinkedHashMap<>(), cred,
                false, false, true, false);
        return data.path("refresh").asBoolean(false);
    }

    /**
     * 对应 Credential.refresh()
     */
    public ObjectNode refresh(Credential credential) {
        Credential cred = credential != null ? credential : new Credential();
        cred.raiseForNoBiliJct();
        cred.raiseForNoAcTimeValue();

        String refreshCsrf = getRefreshCsrf(cred);
        Map<String, Object> data = new LinkedHashMap<>();
        data.put("csrf", cred.getBili_jct());
        data.put("refresh_csrf", refreshCsrf);
        data.put("refresh_token", cred.getAc_time_value());
        data.put("source", "main_web");
        Map<String, String> cookies = new LinkedHashMap<>(cred.getCookies());
        cookies.put("buvid3", UUID.randomUUID().toString());

        BilibiliHttpResponse res = api.postFormWithCookies(API_REFRESH_COOKIE, data, cookies, null);
        if (res.status != 200) {
            throw new BilibiliApiException(res.status, "刷新 Cookies 失败");
        }
        JsonNode json = api.parseJson(res.body);
        if (json == null || json.path("code").asInt(-1) != 0) {
            throw new BilibiliApiException(json == null ? -1 : json.path("code").asInt(-1), "刷新 Cookies 失败");
        }
        String sessdata = setCookie(res, "SESSDATA");
        String biliJct = setCookie(res, "bili_jct");
        String dedeuserid = setCookie(res, "DedeUserID");
        if (sessdata == null || biliJct == null || dedeuserid == null) {
            throw new BilibiliApiException(-1, "刷新 Cookies 失败: 返回的 Set-Cookie 不完整");
        }
        String newRefreshToken = json.path("data").path("refresh_token").asText("");
        Credential newCredential = new Credential(sessdata, biliJct, null, null, dedeuserid, newRefreshToken);

        Map<String, Object> confirmData = new LinkedHashMap<>();
        confirmData.put("csrf", newCredential.getBili_jct());
        confirmData.put("refresh_token", cred.getAc_time_value());
        api.requestData("POST", API_CONFIRM_REFRESH, new LinkedHashMap<>(), confirmData,
                newCredential, false, false, true, false, false, false);

        ObjectNode result = api.getObjectMapper().createObjectNode();
        result.put("sessdata", newCredential.getSessdata());
        result.put("bili_jct", newCredential.getBili_jct());
        result.put("dedeuserid", newCredential.getDedeuserid());
        result.put("ac_time_value", newCredential.getAc_time_value());
        return result;
    }

    private String getRefreshCsrf(Credential cred) {
        String correspondPath = getCorrespondPath();
        Map<String, String> cookies = new LinkedHashMap<>(cred.getCookies());
        cookies.put("buvid3", UUID.randomUUID().toString());
        BilibiliHttpResponse res = api.getWithCookies(API_CORRESPOND + correspondPath,
                new LinkedHashMap<>(), cookies, null);
        if (res.status == 404) {
            throw new BilibiliApiException(404, "correspondPath 过期或错误。");
        }
        if (res.status != 200) {
            throw new BilibiliApiException(res.status, "获取刷新 Cookies 的 csrf 失败。");
        }
        Matcher matcher = REFRESH_CSRF_PATTERN.matcher(res.body);
        if (matcher.find()) {
            return matcher.group(1);
        }
        throw new BilibiliApiException(-1, "获取刷新 Cookies 的 csrf 失败: 未匹配到 refresh_csrf");
    }

    private String getCorrespondPath() {
        try {
            String plain = "refresh_" + System.currentTimeMillis();
            byte[] keyBytes = Base64.getDecoder().decode(PUBLIC_KEY);
            PublicKey publicKey = KeyFactory.getInstance("RSA")
                    .generatePublic(new X509EncodedKeySpec(keyBytes));
            Cipher cipher = Cipher.getInstance("RSA/ECB/OAEPPadding");
            OAEPParameterSpec oaep = new OAEPParameterSpec("SHA-256", "MGF1",
                    MGF1ParameterSpec.SHA256, PSource.PSpecified.DEFAULT);
            cipher.init(Cipher.ENCRYPT_MODE, publicKey, oaep);
            byte[] encrypted = cipher.doFinal(plain.getBytes(StandardCharsets.UTF_8));
            StringBuilder sb = new StringBuilder(encrypted.length * 2);
            for (byte b : encrypted) {
                sb.append(Character.forDigit((b >> 4) & 0xF, 16));
                sb.append(Character.forDigit(b & 0xF, 16));
            }
            return sb.toString();
        } catch (Exception e) {
            throw new BilibiliApiException(-1, "生成 correspondPath 失败: " + e.getMessage(), e);
        }
    }

    private String setCookie(BilibiliHttpResponse res, String name) {
        String value = null;
        for (String header : res.headers.values("Set-Cookie")) {
            String first = header;
            int semi = first.indexOf(';');
            if (semi >= 0) {
                first = first.substring(0, semi);
            }
            int eq = first.indexOf('=');
            if (eq <= 0) {
                continue;
            }
            String key = first.substring(0, eq).trim();
            if (!key.equals(name)) {
                continue;
            }
            String val = first.substring(eq + 1).trim();
            if (val.length() >= 2 && val.startsWith("\"") && val.endsWith("\"")) {
                val = val.substring(1, val.length() - 1);
            }
            value = val;
        }
        return value;
    }
}
