package github.nooblong.btncm.netmusic;

import cn.hutool.core.util.StrUtil;
import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.fasterxml.jackson.databind.node.ObjectNode;
import github.nooblong.btncm.utils.CryptoUtil;
import github.nooblong.btncm.utils.OkUtil;
import lombok.extern.slf4j.Slf4j;
import okhttp3.FormBody;
import okhttp3.HttpUrl;
import okhttp3.OkHttpClient;
import okhttp3.Request;
import okhttp3.RequestBody;
import okhttp3.Response;
import okhttp3.ResponseBody;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.security.SecureRandom;
import java.util.Base64;
import java.util.LinkedHashMap;
import java.util.Locale;
import java.util.Map;
import java.util.concurrent.ThreadLocalRandom;
import java.util.concurrent.atomic.AtomicInteger;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/**
 * 对齐 netease-js-api util/request.js 的请求构造与发送逻辑
 */
@Slf4j
public final class NeteaseRequest {

    public static final String DOMAIN = "https://music.163.com";
    public static final String API_DOMAIN = "https://interface.music.163.com";
    public static final String EAPI_DOMAIN = "https://interfacepc.music.163.com";

    private static final String CHECK_TOKEN = "9ca17ae2e6ffcda170e2e6ee8af14fbabdb988f225b3868eb2c15a879b9a83d274a790ac8ff54a97b889d5d42af0feaec3b92af58cff99c470a7eafd88f75e839a9ea7c14e909da883e83fb692a3abdb6b92adee9e";

    private static final String WEAPI_UA = "Mozilla/5.0 (Macintosh; Intel Mac OS X 10_15_7) AppleWebKit/537.36 (KHTML, like Gecko) Chrome/124.0.0.0 Safari/537.36 Edg/124.0.0.0";
    private static final String OSX_UA = "Mozilla/5.0 (Macintosh; Intel Mac OS X 10_15_7) AppleWebKit/537.36 (KHTML, like Gecko) Chrome/124.0.0.0 Safari/537.36";
    private static final String IPHONE_API_UA = "NeteaseMusic 9.0.90/5038 (iPhone; iOS 16.2; zh_CN)";

    private static final ObjectMapper OBJECT_MAPPER = new ObjectMapper();
    private static final SecureRandom SECURE_RANDOM = new SecureRandom();

    private static final class OsProfile {
        final String os;
        final String appver;
        final String osver;
        final String channel;

        OsProfile(String os, String appver, String osver, String channel) {
            this.os = os;
            this.appver = appver;
            this.osver = osver;
            this.channel = channel;
        }
    }

    private static final Map<String, OsProfile> OS_MAP = new LinkedHashMap<>();

    static {
        OS_MAP.put("pc", new OsProfile("pc", "3.1.17.204416", "Microsoft-Windows-10-Professional-build-19045-64bit", "netease"));
        OS_MAP.put("linux", new OsProfile("linux", "1.2.1.0428", "Deepin 20.9", "netease"));
        OS_MAP.put("android", new OsProfile("android", "8.20.20.231215173437", "14", "xiaomi"));
        OS_MAP.put("iphone", new OsProfile("iPhone OS", "9.0.90", "16.2", "distribution"));
        OS_MAP.put("osx", new OsProfile("osx", "3.1.10.5100", "15.5", "netease"));
    }

    /**
     * 预先计算 WNMCID（只计算一次）
     */
    private static final String WNMCID = initWnmcid();

    /**
     * 全局 deviceId，对应 netease-js-api 的 global.deviceId
     */
    private static volatile String globalDeviceId = generateDeviceId();

    /**
     * 服务端下发后全局复用
     */
    private static volatile String NMTID = "";
    private static final AtomicInteger NMTID_RETRIES_LEFT = new AtomicInteger(3);
    private static final Pattern NMTID_PATTERN = Pattern.compile("(?:^|;\\s*)NMTID=([^;]+)");

    private NeteaseRequest() {
    }

    private static String initWnmcid() {
        String characters = "abcdefghijklmnopqrstuvwxyz";
        StringBuilder sb = new StringBuilder();
        for (int i = 0; i < 6; i++) {
            sb.append(characters.charAt(ThreadLocalRandom.current().nextInt(characters.length())));
        }
        return sb + "." + System.currentTimeMillis() + ".01.0";
    }

    public static void setGlobalDeviceId(String deviceId) {
        if (StrUtil.isNotBlank(deviceId)) {
            globalDeviceId = deviceId;
        }
    }

    public static String getGlobalDeviceId() {
        return globalDeviceId;
    }

    public static String generateDeviceId() {
        String hexChars = "0123456789ABCDEF";
        StringBuilder sb = new StringBuilder(52);
        for (int i = 0; i < 52; i++) {
            sb.append(hexChars.charAt(ThreadLocalRandom.current().nextInt(hexChars.length())));
        }
        return sb.toString();
    }

    /**
     * 供注册匿名账号使用：cloudmusic_dll_encode_id
     */
    public static String cloudmusicDllEncodeId(String someId) {
        String xorKey = "3go8&$8*3*3h0k(2)2";
        byte[] xored = new byte[someId.length()];
        for (int i = 0; i < someId.length(); i++) {
            xored[i] = (byte) (someId.charAt(i) ^ xorKey.charAt(i % xorKey.length()));
        }
        try {
            MessageDigest md5 = MessageDigest.getInstance("MD5");
            return Base64.getEncoder().encodeToString(md5.digest(xored));
        } catch (Exception e) {
            throw new RuntimeException(e);
        }
    }

    private static final class CookieContext {
        final LinkedHashMap<String, String> processed;
        final String csrf;
        final boolean hasNmtid;

        CookieContext(LinkedHashMap<String, String> processed, String csrf, boolean hasNmtid) {
            this.processed = processed;
            this.csrf = csrf;
            this.hasNmtid = hasNmtid;
        }
    }

    /**
     * 对应 request.js processCookieObject
     */
    private static CookieContext processCookie(Map<String, String> rawCookies, String crypto, long now) {
        LinkedHashMap<String, String> raw = new LinkedHashMap<>();
        if (rawCookies != null) {
            raw.putAll(rawCookies);
        }
        OsProfile osProfile = OS_MAP.get(raw.get("os"));
        if (osProfile == null) {
            osProfile = OS_MAP.get("pc");
        }
        LinkedHashMap<String, String> processed = new LinkedHashMap<>(raw);
        processed.put("__remember_me", "true");
        processed.put("ntes_kaola_ad", "1");
        String nuid = truthy(raw.get("_ntes_nuid")) ? raw.get("_ntes_nuid") : randomHex(32);
        processed.put("_ntes_nuid", nuid);
        processed.put("_ntes_nnid", truthy(raw.get("_ntes_nnid")) ? raw.get("_ntes_nnid") : nuid + "," + now);
        processed.put("WNMCID", truthy(raw.get("WNMCID")) ? raw.get("WNMCID") : WNMCID);
        processed.put("WEVNSM", truthy(raw.get("WEVNSM")) ? raw.get("WEVNSM") : "1.0.0");
        processed.put("osver", truthy(raw.get("osver")) ? raw.get("osver") : osProfile.osver);
        processed.put("deviceId", truthy(raw.get("deviceId")) ? raw.get("deviceId") : globalDeviceId);
        processed.put("os", truthy(raw.get("os")) ? raw.get("os") : osProfile.os);
        processed.put("channel", truthy(raw.get("channel")) ? raw.get("channel") : osProfile.channel);
        processed.put("appver", truthy(raw.get("appver")) ? raw.get("appver") : osProfile.appver);

        String rawNmtid = raw.get("NMTID");
        if (truthy(rawNmtid)) {
            processed.put("NMTID", rawNmtid);
        } else if (truthy(NMTID)) {
            processed.put("NMTID", NMTID);
        } else if (NMTID_RETRIES_LEFT.get() <= 0 || !"eapi".equals(crypto)) {
            processed.put("NMTID", "00O" + randomHex(19));
        }

        if (!truthy(processed.get("MUSIC_U"))) {
            String musicA = truthy(raw.get("MUSIC_A")) ? raw.get("MUSIC_A") : OkUtil.anonymousToken;
            processed.put("MUSIC_A", musicA == null ? "" : musicA);
        }

        String csrf = processed.get("__csrf") == null ? "" : processed.get("__csrf");
        return new CookieContext(processed, csrf, truthy(processed.get("NMTID")));
    }

    /**
     * 对应 request.js eapi/api 分支里的 header 对象
     */
    private static LinkedHashMap<String, String> buildEapiHeader(CookieContext ctx, Map<String, Object> queryMap,
                                                                 String crypto, long now) {
        LinkedHashMap<String, String> processed = ctx.processed;
        LinkedHashMap<String, String> header = new LinkedHashMap<>();
        header.put("osver", processed.get("osver"));
        header.put("deviceId", processed.get("deviceId"));
        header.put("os", processed.get("os"));
        header.put("appver", processed.get("appver"));
        header.put("versioncode", truthy(processed.get("versioncode")) ? processed.get("versioncode") : "140");
        header.put("mobilename", truthy(processed.get("mobilename")) ? processed.get("mobilename") : "");
        header.put("buildver", truthy(processed.get("buildver")) ? processed.get("buildver") : String.valueOf(now).substring(0, 10));
        header.put("resolution", truthy(processed.get("resolution")) ? processed.get("resolution") : "1920x1080");
        header.put("__csrf", ctx.csrf);
        header.put("channel", processed.get("channel"));
        long requestRandom = (long) Math.floor(ThreadLocalRandom.current().nextDouble() * 1000);
        header.put("requestId", now + "_" + String.format("%04d", requestRandom));
        if (queryMap != null && truthy(queryMap.get("checkToken"))) {
            header.put("X-antiCheatToken", CHECK_TOKEN);
        }
        if (truthy(processed.get("MUSIC_U"))) {
            header.put("MUSIC_U", processed.get("MUSIC_U"));
        }
        if (truthy(processed.get("MUSIC_A"))) {
            header.put("MUSIC_A", processed.get("MUSIC_A"));
        }
        if ("eapi".equals(crypto) && truthy(processed.get("NMTID"))) {
            header.put("NMTID", processed.get("NMTID"));
        }
        return header;
    }

    /**
     * 对应 request.js createRequest 主体
     */
    public static JsonNode execute(BaseModule module, ObjectNode paramNode, Map<String, String> moduleHeaders,
                                   Map<String, Object> queryMap, Map<String, String> rawCookies, OkHttpClient client) {
        String uri = module.getUrl();
        if (uri == null || !uri.startsWith("/api/")) {
            throw new IllegalArgumentException("接口路径必须以 /api/ 开头: " + uri + " (" + module.getClass().getName() + ")");
        }
        String crypto = module.getType();
        if (StrUtil.isBlank(crypto)) {
            crypto = "eapi";
        }
        long now = System.currentTimeMillis();
        CookieContext ctx = processCookie(rawCookies, crypto, now);

        LinkedHashMap<String, String> headers = new LinkedHashMap<>();
        if (moduleHeaders != null) {
            moduleHeaders.forEach((k, v) -> {
                if (k != null && v != null && !"cookie".equalsIgnoreCase(k)) {
                    headers.put(k, v);
                }
            });
        }
        Object ipValue = queryMap == null ? null
                : (queryMap.get("realIP") != null ? queryMap.get("realIP") : queryMap.get("ip"));
        if (truthy(ipValue)) {
            headers.put("X-Real-IP", String.valueOf(ipValue));
            headers.put("X-Forwarded-For", String.valueOf(ipValue));
        }
        headers.put("Accept", "application/json, text/plain, */*");

        boolean encryptResponse = resolveEncryptResponse(queryMap, paramNode);
        paramNode.put("e_r", encryptResponse);

        String finalUrl;
        RequestBody formBody;
        if ("weapi".equals(crypto)) {
            headers.put("Referer", DOMAIN);
            headers.put("User-Agent", resolveUa(queryMap, WEAPI_UA));
            paramNode.put("csrf_token", ctx.csrf);
            String[] weapiEncrypt = CryptoUtil.weapiEncrypt(paramNode.toString());
            formBody = new FormBody.Builder()
                    .add("params", weapiEncrypt[0])
                    .add("encSecKey", weapiEncrypt[1])
                    .build();
            finalUrl = DOMAIN + "/weapi/" + uri.substring(5);
            headers.put("Cookie", cookieObjToString(ctx.processed));
        } else if ("eapi".equals(crypto)) {
            LinkedHashMap<String, String> eapiHeader = buildEapiHeader(ctx, queryMap, crypto, now);
            headers.put("Cookie", createHeaderCookie(eapiHeader));
            String defaultUa = "osx".equals(ctx.processed.get("os")) ? OSX_UA : IPHONE_API_UA;
            headers.put("User-Agent", resolveUa(queryMap, defaultUa));
            ObjectNode headerNode = OBJECT_MAPPER.createObjectNode();
            eapiHeader.forEach((k, v) -> {
                if (v != null) {
                    headerNode.put(k, v);
                }
            });
            paramNode.set("header", headerNode);
            String eapiEncrypt = CryptoUtil.eapiEncrypt(uri, paramNode.toString());
            formBody = new FormBody.Builder().add("params", eapiEncrypt).build();
            finalUrl = EAPI_DOMAIN + "/eapi/" + uri.substring(5);
        } else {
            throw new IllegalArgumentException("不支持的加密方式: " + crypto);
        }

        Request request = new Request.Builder()
                .url(finalUrl)
                .headers(OkUtil.justAddHeaders(headers))
                .method(module.getMethod().toUpperCase(Locale.ROOT), formBody)
                .build();

        if (log.isDebugEnabled()) {
            log.debug("请求网易 {} {} type={}", module.getMethod(), finalUrl, crypto);
        }

        try (Response response = client.newCall(request).execute()) {
            captureNmtidIfNeeded(crypto, ctx, response);
            ResponseBody responseBody = response.body();
            String bodyString = responseBody == null ? "" : responseBody.string();
            if (StrUtil.isBlank(bodyString)) {
                return OBJECT_MAPPER.createObjectNode();
            }
            return OBJECT_MAPPER.readTree(bodyString);
        } catch (IOException e) {
            throw new RuntimeException(e);
        }
    }

    private static void captureNmtidIfNeeded(String crypto, CookieContext ctx, Response response) {
        if (!"eapi".equals(crypto)) {
            return;
        }
        if (ctx.hasNmtid) {
            return;
        }
        synchronized (NeteaseRequest.class) {
            if (truthy(NMTID) || NMTID_RETRIES_LEFT.get() <= 0) {
                return;
            }
            NMTID_RETRIES_LEFT.decrementAndGet();
            for (String setCookie : response.headers("Set-Cookie")) {
                Matcher matcher = NMTID_PATTERN.matcher(setCookie);
                if (matcher.find()) {
                    NMTID = matcher.group(1);
                }
            }
        }
    }

    private static boolean resolveEncryptResponse(Map<String, Object> queryMap, ObjectNode paramNode) {
        Object value = null;
        if (queryMap != null && queryMap.get("e_r") != null) {
            value = queryMap.get("e_r");
        } else if (paramNode.has("e_r")) {
            value = paramNode.get("e_r");
        }
        if (value == null) {
            return false;
        }
        if (value instanceof Boolean b) {
            return b;
        }
        if (value instanceof JsonNode node) {
            return node.asBoolean(false);
        }
        String s = String.valueOf(value);
        if (s.isEmpty()) {
            return false;
        }
        return "true".equals(s) || "1".equals(s);
    }

    private static String resolveUa(Map<String, Object> queryMap, String defaultUa) {
        if (queryMap != null) {
            Object ua = queryMap.get("ua");
            if (ua != null && StrUtil.isNotBlank(String.valueOf(ua))) {
                return String.valueOf(ua);
            }
        }
        return defaultUa;
    }

    private static String cookieObjToString(Map<String, String> cookie) {
        StringBuilder sb = new StringBuilder();
        boolean first = true;
        for (Map.Entry<String, String> entry : cookie.entrySet()) {
            if (!first) {
                sb.append("; ");
            }
            first = false;
            sb.append(encodeURIComponent(entry.getKey())).append('=').append(encodeURIComponent(entry.getValue()));
        }
        return sb.toString();
    }

    private static String createHeaderCookie(Map<String, String> header) {
        return cookieObjToString(header);
    }

    private static String encodeURIComponent(String s) {
        if (s == null) {
            return "";
        }
        byte[] bytes = s.getBytes(StandardCharsets.UTF_8);
        StringBuilder sb = new StringBuilder(bytes.length);
        for (byte b : bytes) {
            int c = b & 0xFF;
            if ((c >= 'A' && c <= 'Z') || (c >= 'a' && c <= 'z') || (c >= '0' && c <= '9')
                    || c == '-' || c == '_' || c == '.' || c == '!' || c == '~' || c == '*'
                    || c == '\'' || c == '(' || c == ')') {
                sb.append((char) c);
            } else {
                sb.append('%');
                sb.append(Character.toUpperCase(Character.forDigit((c >> 4) & 0xF, 16)));
                sb.append(Character.toUpperCase(Character.forDigit(c & 0xF, 16)));
            }
        }
        return sb.toString();
    }

    private static String randomHex(int byteLength) {
        byte[] bytes = new byte[byteLength];
        SECURE_RANDOM.nextBytes(bytes);
        StringBuilder sb = new StringBuilder(byteLength * 2);
        for (byte b : bytes) {
            sb.append(Character.forDigit((b >> 4) & 0xF, 16));
            sb.append(Character.forDigit(b & 0xF, 16));
        }
        return sb.toString();
    }

    private static boolean truthy(Object value) {
        if (value == null) {
            return false;
        }
        if (value instanceof Boolean b) {
            return b;
        }
        if (value instanceof Number n) {
            return n.doubleValue() != 0;
        }
        if (value instanceof CharSequence cs) {
            return cs.length() > 0;
        }
        if (value instanceof JsonNode node) {
            if (node.isNull() || node.isMissingNode()) {
                return false;
            }
            if (node.isBoolean()) {
                return node.asBoolean();
            }
            if (node.isNumber()) {
                return node.asDouble() != 0;
            }
            return StrUtil.isNotEmpty(node.asText());
        }
        return true;
    }
}
