package github.nooblong.btncm.bilibili;

import cn.hutool.core.util.StrUtil;
import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.node.ObjectNode;
import github.nooblong.btncm.bilibiliapi.BilibiliApiClient;
import github.nooblong.btncm.bilibiliapi.BilibiliApiException;
import github.nooblong.btncm.bilibiliapi.BilibiliHttpResponse;
import github.nooblong.btncm.bilibiliapi.Credential;
import github.nooblong.btncm.bilibiliapi.LoginApi;
import github.nooblong.btncm.entity.SysUser;
import github.nooblong.btncm.exception.BusinessException;
import lombok.extern.slf4j.Slf4j;
import okhttp3.HttpUrl;
import org.springframework.stereotype.Service;

import java.net.URLDecoder;
import java.nio.charset.StandardCharsets;
import java.util.LinkedHashMap;
import java.util.Map;

/**
 * B 站账号凭证校验、刷新与扫码登录能力。
 */
@Slf4j
@Service
public class BilibiliAuthService {

    private final BilibiliApiClient apiClient;
    private final BilibiliCredentialManager credentialManager;

    public BilibiliAuthService(BilibiliApiClient apiClient, BilibiliCredentialManager credentialManager) {
        this.apiClient = apiClient;
        this.credentialManager = credentialManager;
    }

    private ObjectNode wrap(JsonNode data) {
        return apiClient.getApi().wrapResult(data);
    }

    /**
     * 检查凭据是否需要刷新
     */
    public boolean checkRefresh(Credential credential) {
        return apiClient.credential().checkRefresh(credential);
    }

    /**
     * 刷新 b 站凭据
     */
    public Credential refresh(Credential credential) {
        JsonNode data = apiClient.credential().refresh(credential);
        return new Credential(
                data.path("sessdata").asText(""),
                data.path("bili_jct").asText(""),
                null,
                null,
                data.path("dedeuserid").asText(""),
                data.path("ac_time_value").asText("")
        );
    }

    /**
     * 解析 SESSDATA 中的过期时间（格式：{id},{过期秒级时间戳},{hash}），返回毫秒时间戳
     */
    public static Long parseSessdataExpireAt(String sessdata) {
        if (StrUtil.isBlank(sessdata)) {
            return null;
        }
        String decoded;
        try {
            decoded = URLDecoder.decode(sessdata, StandardCharsets.UTF_8);
        } catch (Exception e) {
            decoded = sessdata;
        }
        String[] parts = decoded.split(",");
        if (parts.length < 2) {
            return null;
        }
        try {
            long value = Long.parseLong(parts[1].trim());
            if (value <= 0) {
                return null;
            }
            return value < 100000000000L ? value * 1000 : value;
        } catch (NumberFormatException e) {
            return null;
        }
    }

    /**
     * 汇总当前凭据的 Cookie 过期时间与大会员状态
     */
    public Map<String, Object> getCookieInfo(Credential credential) {
        Map<String, Object> data = new LinkedHashMap<>();
        boolean hasCookie = credential != null && credential.hasSessdata();
        Long expireAt = hasCookie ? parseSessdataExpireAt(credential.getSessdata()) : null;
        data.put("hasCookie", hasCookie);
        data.put("expireAt", expireAt);
        data.put("expired", expireAt != null && expireAt <= System.currentTimeMillis());
        data.put("vipKnown", false);
        data.put("isVip", false);
        data.put("vipLabel", "");
        data.put("vipDueAt", null);
        data.put("nickname", "");
        data.put("avatarUrl", "");
        data.put("uid", null);
        if (!hasCookie) {
            return data;
        }
        try {
            JsonNode nav = apiClient.user().getNavInfo(credential);
            if (nav != null && nav.path("isLogin").asBoolean(true)) {
                boolean isVip = nav.path("vipStatus").asInt(0) == 1;
                String vipLabel = "";
                JsonNode labelNode = nav.path("vip").path("label");
                if (labelNode.isObject()) {
                    vipLabel = labelNode.path("text").asText("");
                }
                if (StrUtil.isBlank(vipLabel)) {
                    JsonNode vipLabelNode = nav.path("vip_label");
                    if (vipLabelNode.isObject()) {
                        vipLabel = vipLabelNode.path("text").asText("");
                    } else if (vipLabelNode.isTextual()) {
                        vipLabel = vipLabelNode.asText("");
                    }
                }
                long dueDate = nav.path("vip").path("due_date").asLong(0);
                data.put("vipKnown", true);
                data.put("isVip", isVip);
                data.put("vipLabel", vipLabel);
                data.put("vipDueAt", dueDate > 0 ? dueDate : null);
                data.put("nickname", nav.path("uname").asText(""));
                data.put("avatarUrl", nav.path("face").asText(""));
                long mid = nav.path("mid").asLong(0);
                data.put("uid", mid > 0 ? mid : null);
            }
        } catch (Exception e) {
            log.warn("获取B站大会员信息失败: {}", e.getMessage());
        }
        return data;
    }

    /**
     * 获取当前凭据对应的个人信息
     */
    public JsonNode getSelfInfo() {
        return getSelfInfo(credentialManager.current());
    }

    /**
     * 获取指定凭据对应的个人信息
     */
    public JsonNode getSelfInfo(Credential credential) {
        JsonNode response = wrap(apiClient.user().getSelfInfo(credential));
        if (response == null || response.path("code").asInt() == -1) {
            throw new BusinessException("获取个人信息失败");
        }
        return response;
    }

    /**
     * 生成 b 站登录二维码
     */
    public JsonNode updateQrcodeData() {
        return wrap(apiClient.login().generateQrcode());
    }

    /**
     * b 站二维码登录
     */
    public JsonNode loginWithKey(String key, SysUser user) {
        LoginApi loginApi = apiClient.login();
        BilibiliHttpResponse pollResponse = loginApi.checkStateRaw(key);
        if (pollResponse.status != 200) {
            throw new BilibiliApiException(pollResponse.status, pollResponse.body);
        }
        JsonNode json = apiClient.getApi().parseJson(pollResponse.body);
        if (json == null) {
            throw new BilibiliApiException(-1, "扫码状态查询失败: 无法解析响应");
        }
        int topCode = json.path("code").asInt(-1);
        if (topCode != 0) {
            throw new BilibiliApiException(topCode, json.path("message").asText("扫码状态查询失败"));
        }
        JsonNode data = json.path("data");
        ObjectNode response = wrap(data);
        if (data.path("code").asInt(-1) != 0) {
            return response;
        }

        // 登录成功：优先从轮询响应的 Set-Cookie 里取 Cookie
        Map<String, String> cookies = new LinkedHashMap<>(pollResponse.setCookies());
        String url = data.path("url").asText("");
        // 兼容旧流程：Cookie 直接拼在 data.url 的查询参数里
        extractCookiesFromUrl(url, cookies);
        // 新流程：data.url 是带 ticket 的 crossDomain 链接，需请求后从响应头 Set-Cookie 取 Cookie
        if (isBiliCookieMissing(cookies)) {
            followCrossDomainForCookies(loginApi, url, cookies);
        }

        String sessdata = cookies.get("SESSDATA");
        String biliJct = cookies.get("bili_jct");
        String dedeuserid = cookies.get("DedeUserID");
        if (StrUtil.isBlank(sessdata) || StrUtil.isBlank(biliJct)) {
            log.warn("B站扫码登录成功但未获取到 Cookie，url={}, keys={}", url, cookies.keySet());
            throw new BilibiliApiException(-1, "登录成功但未能获取到 SESSDATA / bili_jct，请重新扫码");
        }

        String refreshToken = data.path("refresh_token").asText("");
        if (StrUtil.isBlank(refreshToken)) {
            refreshToken = firstNotBlank(cookies.get("refresh_token"), cookies.get("ac_time_value"));
        }

        Credential credential = new Credential(sessdata, biliJct, null, null, dedeuserid, refreshToken);
        credentialManager.save(user, credential);
        return response;
    }

    private void extractCookiesFromUrl(String url, Map<String, String> cookies) {
        if (StrUtil.isBlank(url)) {
            return;
        }
        int queryStart = url.indexOf('?');
        if (queryStart < 0 || queryStart == url.length() - 1) {
            return;
        }
        for (String pair : url.substring(queryStart + 1).split("&")) {
            int eq = pair.indexOf('=');
            if (eq <= 0) {
                continue;
            }
            String name = pair.substring(0, eq);
            String value = pair.substring(eq + 1);
            if (value.isEmpty()) {
                continue;
            }
            if ("SESSDATA".equals(name)) {
                cookies.putIfAbsent(name, value.replace(",", "%2C").replace("/", "%2F"));
            } else if ("bili_jct".equals(name) || "DedeUserID".equals(name)) {
                cookies.putIfAbsent(name, value);
            }
        }
    }

    private boolean isBiliCookieMissing(Map<String, String> cookies) {
        return StrUtil.isBlank(cookies.get("SESSDATA")) || StrUtil.isBlank(cookies.get("bili_jct"));
    }

    /**
     * 手动跟随 crossDomain 跳转（不自动重定向），逐跳收集 Set-Cookie，直到拿到 SESSDATA 和 bili_jct。
     */
    private void followCrossDomainForCookies(LoginApi loginApi, String url, Map<String, String> cookies) {
        if (StrUtil.isBlank(url) || !url.startsWith("http")) {
            return;
        }
        String current = url;
        for (int i = 0; i < 3; i++) {
            BilibiliHttpResponse res = loginApi.followCrossDomain(current, cookies);
            cookies.putAll(res.setCookies());
            if (!isBiliCookieMissing(cookies)) {
                return;
            }
            String location = res.headers.get("Location");
            if (res.status < 300 || res.status >= 400 || StrUtil.isBlank(location)) {
                return;
            }
            HttpUrl base = HttpUrl.parse(current);
            HttpUrl next = base != null ? base.resolve(location) : null;
            if (next == null) {
                return;
            }
            current = next.toString();
        }
    }

    private static String firstNotBlank(String... values) {
        for (String value : values) {
            if (StrUtil.isNotBlank(value)) {
                return value;
            }
        }
        return "";
    }
}
