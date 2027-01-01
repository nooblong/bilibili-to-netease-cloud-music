package github.nooblong.btncm.netmusicapi;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.fasterxml.jackson.databind.node.ObjectNode;
import okhttp3.Cookie;
import okhttp3.FormBody;
import okhttp3.Headers;
import okhttp3.HttpUrl;
import okhttp3.MediaType;
import okhttp3.OkHttpClient;
import okhttp3.Protocol;
import okhttp3.Request;
import okhttp3.RequestBody;
import okhttp3.Response;
import okhttp3.ResponseBody;
import okio.BufferedSink;
import okio.Okio;
import okio.Source;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.w3c.dom.Document;
import org.xml.sax.InputSource;

import javax.xml.parsers.DocumentBuilderFactory;
import java.io.IOException;
import java.io.InputStream;
import java.io.StringReader;
import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.security.SecureRandom;
import java.util.ArrayList;
import java.util.Base64;
import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.concurrent.ThreadLocalRandom;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.atomic.AtomicInteger;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/**
 * 网易云请求核心：加密封装、Cookie 组装、响应解析以及原始 HTTP 请求，
 * 全部在本包内部完成，不依赖项目内其他工具类。
 */
final class NeteaseHttp {

    static final ObjectMapper MAPPER = new ObjectMapper();

    static final String DOMAIN = "https://music.163.com";
    static final String EAPI_DOMAIN = "https://interfacepc.music.163.com";

    private static final Logger log = LoggerFactory.getLogger(NeteaseHttp.class);

    private static final String WEAPI_UA = "Mozilla/5.0 (Macintosh; Intel Mac OS X 10_15_7) AppleWebKit/537.36 (KHTML, like Gecko) Chrome/124.0.0.0 Safari/537.36 Edg/124.0.0.0";
    private static final String OSX_UA = "Mozilla/5.0 (Macintosh; Intel Mac OS X 10_15_7) AppleWebKit/537.36 (KHTML, like Gecko) Chrome/124.0.0.0 Safari/537.36";
    private static final String IPHONE_API_UA = "NeteaseMusic 9.0.90/5038 (iPhone; iOS 16.2; zh_CN)";
    private static final String DEFAULT_ANONYMOUS_TOKEN = "1f5fa7b6a6a9f81a11886e5186fde7fb74afecc68539838b34fd4c1fc57b40cc4b7f5273fc3921d1f66807bb86d2c6cb1366ed0860abc362e189299846f5e4182c0190c476579d923324751bcc9aaf44c3061cd18d77b7a0";

    private record OsProfile(String os, String appver, String osver, String channel) {
    }

    private static final Map<String, OsProfile> OS_MAP = Map.of(
            "pc", new OsProfile("pc", "3.1.17.204416", "Microsoft-Windows-10-Professional-build-19045-64bit", "netease"),
            "linux", new OsProfile("linux", "1.2.1.0428", "Deepin 20.9", "netease"),
            "android", new OsProfile("android", "8.20.20.231215173437", "14", "xiaomi"),
            "iphone", new OsProfile("iPhone OS", "9.0.90", "16.2", "distribution"),
            "osx", new OsProfile("osx", "3.1.10.5100", "15.5", "netease")
    );

    private static final String WNMCID = initWnmcid();
    private static final SecureRandom SECURE_RANDOM = new SecureRandom();
    private static final AtomicInteger NMTID_RETRIES_LEFT = new AtomicInteger(3);
    private static final Pattern NMTID_PATTERN = Pattern.compile("(?:^|;\\s*)NMTID=([^;]+)");

    private static volatile String globalDeviceId = generateDeviceId();
    private static volatile String NMTID = "";
    private static volatile String anonymousToken = DEFAULT_ANONYMOUS_TOKEN;

    private final OkHttpClient client;

    NeteaseHttp(OkHttpClient client) {
        this.client = client != null ? client : new OkHttpClient.Builder()
                .protocols(Collections.singletonList(Protocol.HTTP_1_1))
                .readTimeout(1, TimeUnit.MINUTES)
                .writeTimeout(1, TimeUnit.MINUTES)
                .connectTimeout(1, TimeUnit.MINUTES)
                .build();
    }

    ObjectNode newParams() {
        return MAPPER.createObjectNode();
    }

    JsonNode request(String crypto, String uri, ObjectNode params, Map<String, String> headers,
                     Map<String, String> cookies) {
        return requestWithCookies(crypto, uri, params, headers, cookies).body();
    }

    NeteaseResponse requestWithCookies(String crypto, String uri, ObjectNode params,
                                       Map<String, String> moduleHeaders, Map<String, String> cookies) {
        if (uri == null || !uri.startsWith("/api/")) {
            throw new IllegalArgumentException("接口路径必须以 /api/ 开头: " + uri);
        }
        if (isBlank(crypto)) {
            crypto = "eapi";
        }
        long now = System.currentTimeMillis();
        CookieContext ctx = processCookie(cookies, crypto, now);

        LinkedHashMap<String, String> headers = new LinkedHashMap<>();
        if (moduleHeaders != null) {
            moduleHeaders.forEach((k, v) -> {
                if (k != null && v != null && !"cookie".equalsIgnoreCase(k)) {
                    headers.put(k, v);
                }
            });
        }
        headers.put("Accept", "application/json, text/plain, */*");
        params.put("e_r", false);

        String finalUrl;
        RequestBody formBody;
        if ("weapi".equals(crypto)) {
            headers.put("Referer", DOMAIN);
            headers.put("User-Agent", WEAPI_UA);
            params.put("csrf_token", ctx.csrf);
            String[] encrypted = NeteaseCrypto.weapiEncrypt(params.toString());
            formBody = new FormBody.Builder()
                    .add("params", encrypted[0])
                    .add("encSecKey", encrypted[1])
                    .build();
            finalUrl = DOMAIN + "/weapi/" + uri.substring(5);
            headers.put("Cookie", cookieMapToString(ctx.processed));
        } else if ("eapi".equals(crypto)) {
            LinkedHashMap<String, String> eapiHeader = buildEapiHeader(ctx, now);
            headers.put("Cookie", cookieMapToString(eapiHeader));
            headers.put("User-Agent", "osx".equals(ctx.processed.get("os")) ? OSX_UA : IPHONE_API_UA);
            ObjectNode headerNode = MAPPER.createObjectNode();
            eapiHeader.forEach((k, v) -> {
                if (v != null) {
                    headerNode.put(k, v);
                }
            });
            params.set("header", headerNode);
            String encrypted = NeteaseCrypto.eapiEncrypt(uri, params.toString());
            formBody = new FormBody.Builder().add("params", encrypted).build();
            finalUrl = EAPI_DOMAIN + "/eapi/" + uri.substring(5);
        } else {
            throw new IllegalArgumentException("不支持的加密方式: " + crypto);
        }

        Request request = new Request.Builder()
                .url(finalUrl)
                .headers(justAddHeaders(headers))
                .post(formBody)
                .build();
        if (log.isDebugEnabled()) {
            log.debug("请求网易 {} type={}", finalUrl, crypto);
        }

        try (Response response = client.newCall(request).execute()) {
            captureNmtidIfNeeded(crypto, ctx, response);
            List<Cookie> responseCookies = new ArrayList<>();
            HttpUrl url = request.url();
            for (String setCookie : response.headers("Set-Cookie")) {
                Cookie cookie = Cookie.parse(url, setCookie);
                if (cookie != null) {
                    responseCookies.add(cookie);
                }
            }
            ResponseBody responseBody = response.body();
            String bodyString = responseBody == null ? "" : responseBody.string();
            JsonNode json;
            if (isBlank(bodyString)) {
                json = MAPPER.createObjectNode();
            } else {
                json = MAPPER.readTree(bodyString);
            }
            return new NeteaseResponse(json, responseCookies);
        } catch (IOException e) {
            throw new RuntimeException(e);
        }
    }

    // ------------------------------ Cookie 与签名处理 ------------------------------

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
        processed.put("osver", truthy(raw.get("osver")) ? raw.get("osver") : osProfile.osver());
        processed.put("deviceId", truthy(raw.get("deviceId")) ? raw.get("deviceId") : globalDeviceId);
        processed.put("os", truthy(raw.get("os")) ? raw.get("os") : osProfile.os());
        processed.put("channel", truthy(raw.get("channel")) ? raw.get("channel") : osProfile.channel());
        processed.put("appver", truthy(raw.get("appver")) ? raw.get("appver") : osProfile.appver());

        String rawNmtid = raw.get("NMTID");
        if (truthy(rawNmtid)) {
            processed.put("NMTID", rawNmtid);
        } else if (truthy(NMTID)) {
            processed.put("NMTID", NMTID);
        } else if (NMTID_RETRIES_LEFT.get() <= 0 || !"eapi".equals(crypto)) {
            processed.put("NMTID", "00O" + randomHex(19));
        }

        if (!truthy(processed.get("MUSIC_U"))) {
            String musicA = truthy(raw.get("MUSIC_A")) ? raw.get("MUSIC_A") : anonymousToken;
            processed.put("MUSIC_A", musicA == null ? "" : musicA);
        }

        String csrf = processed.get("__csrf") == null ? "" : processed.get("__csrf");
        return new CookieContext(processed, csrf, truthy(processed.get("NMTID")));
    }

    private static LinkedHashMap<String, String> buildEapiHeader(CookieContext ctx, long now) {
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
        if (truthy(processed.get("MUSIC_U"))) {
            header.put("MUSIC_U", processed.get("MUSIC_U"));
        }
        if (truthy(processed.get("MUSIC_A"))) {
            header.put("MUSIC_A", processed.get("MUSIC_A"));
        }
        if (truthy(processed.get("NMTID"))) {
            header.put("NMTID", processed.get("NMTID"));
        }
        return header;
    }

    private static void captureNmtidIfNeeded(String crypto, CookieContext ctx, Response response) {
        if (!"eapi".equals(crypto) || ctx.hasNmtid) {
            return;
        }
        synchronized (NeteaseHttp.class) {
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

    private static String cookieMapToString(Map<String, String> cookie) {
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

    private static String initWnmcid() {
        String characters = "abcdefghijklmnopqrstuvwxyz";
        StringBuilder sb = new StringBuilder();
        for (int i = 0; i < 6; i++) {
            sb.append(characters.charAt(ThreadLocalRandom.current().nextInt(characters.length())));
        }
        return sb + "." + System.currentTimeMillis() + ".01.0";
    }

    static String generateDeviceId() {
        String hexChars = "0123456789ABCDEF";
        StringBuilder sb = new StringBuilder(52);
        for (int i = 0; i < 52; i++) {
            sb.append(hexChars.charAt(ThreadLocalRandom.current().nextInt(hexChars.length())));
        }
        return sb.toString();
    }

    static void setGlobalDeviceId(String deviceId) {
        if (!isBlank(deviceId)) {
            globalDeviceId = deviceId;
        }
    }

    static void setAnonymousToken(String token) {
        if (!isBlank(token)) {
            anonymousToken = token;
        }
    }

    static String cloudmusicDllEncodeId(String someId) {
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
            return !node.asText().isEmpty();
        }
        return true;
    }

    static boolean isBlank(String s) {
        return s == null || s.trim().isEmpty();
    }

    // ------------------------------ 原始 HTTP 请求 ------------------------------

    static Headers justAddHeaders(Map<String, String> headers) {
        Headers.Builder builder = new Headers.Builder();
        headers.forEach((k, v) -> {
            if (k != null && v != null) {
                builder.set(k, v);
            }
        });
        return builder.build();
    }

    static RequestBody createRequestBody(MediaType mediaType, InputStream inputStream, long contentLength) {
        return new RequestBody() {
            @Override
            public MediaType contentType() {
                return mediaType;
            }

            @Override
            public long contentLength() {
                return contentLength;
            }

            @Override
            public void writeTo(BufferedSink sink) throws IOException {
                try (Source source = Okio.source(inputStream)) {
                    sink.writeAll(source);
                }
            }
        };
    }

    static Request post(String body, String contentType, String url, Map<String, String> headers, String method) {
        RequestBody requestBody = RequestBody.create(body, MediaType.parse(contentType));
        return new Request.Builder()
                .url(url)
                .method(method.toUpperCase(Locale.ROOT), requestBody)
                .headers(justAddHeaders(headers))
                .build();
    }

    JsonNode getJsonResponse(Request request) {
        try (Response response = client.newCall(request).execute()) {
            ResponseBody body = response.body();
            if (body == null) {
                throw new RuntimeException("响应体为空");
            }
            return MAPPER.readTree(body.string());
        } catch (IOException e) {
            throw new RuntimeException(e);
        }
    }

    JsonNode getJsonResponseWithHeader(Request request) {
        try (Response response = client.newCall(request).execute()) {
            ResponseBody body = response.body();
            if (body == null) {
                throw new RuntimeException("响应体为空");
            }
            JsonNode readTree = MAPPER.readTree(body.string());
            ObjectNode jsonNode;
            if (readTree != null && readTree.isObject()) {
                jsonNode = (ObjectNode) readTree;
            } else {
                jsonNode = MAPPER.createObjectNode();
            }
            for (String name : response.headers().names()) {
                List<String> values = response.headers().values(name);
                if (!values.isEmpty()) {
                    jsonNode.put(name.toLowerCase(Locale.ROOT), values.get(0));
                }
            }
            return jsonNode;
        } catch (IOException e) {
            throw new RuntimeException(e);
        }
    }

    String getStringResponse(Request request) {
        try (Response response = client.newCall(request).execute()) {
            ResponseBody body = response.body();
            if (body == null) {
                throw new RuntimeException("响应体为空");
            }
            return body.string();
        } catch (IOException e) {
            throw new RuntimeException(e);
        }
    }

    Document getXmlResponse(Request request) {
        try (Response response = client.newCall(request).execute()) {
            ResponseBody body = response.body();
            if (body == null) {
                throw new RuntimeException("响应体为空");
            }
            String cleaned = cleanXml(body.string());
            DocumentBuilderFactory factory = DocumentBuilderFactory.newInstance();
            try {
                factory.setFeature("http://apache.org/xml/features/disallow-doctype-decl", true);
            } catch (Exception ignored) {
                // 不支持该特性时忽略
            }
            factory.setExpandEntityReferences(false);
            return factory.newDocumentBuilder().parse(new InputSource(new StringReader(cleaned)));
        } catch (Exception e) {
            throw new RuntimeException(e);
        }
    }

    private static String cleanXml(String s) {
        StringBuilder sb = new StringBuilder(s.length());
        for (int i = 0; i < s.length(); i++) {
            char c = s.charAt(i);
            if (c == 0x9 || c == 0xA || c == 0xD || (c >= 0x20 && c <= 0xD7FF) || (c >= 0xE000 && c <= 0xFFFD)) {
                sb.append(c);
            }
        }
        return sb.toString();
    }
}
