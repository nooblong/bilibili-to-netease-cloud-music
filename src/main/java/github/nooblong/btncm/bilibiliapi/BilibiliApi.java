package github.nooblong.btncm.bilibiliapi;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.fasterxml.jackson.databind.node.NullNode;
import com.fasterxml.jackson.databind.node.ObjectNode;
import lombok.extern.slf4j.Slf4j;
import okhttp3.FormBody;
import okhttp3.Headers;
import okhttp3.HttpUrl;
import okhttp3.MediaType;
import okhttp3.OkHttpClient;
import okhttp3.Request;
import okhttp3.RequestBody;
import okhttp3.Response;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.util.ArrayList;
import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.concurrent.ThreadLocalRandom;
import java.util.concurrent.TimeUnit;

/**
 * 移植自 bilibili_api.utils.network：Api、WBI 签名、buvid、Cookie 处理
 */
@Slf4j
public class BilibiliApi {
    public static final String USER_AGENT = "Mozilla/5.0 (Macintosh; Intel Mac OS X 10_15_7) AppleWebKit/537.36 (KHTML, like Gecko) Chrome/131.0.0.0 Safari/537.36 Edg/131.0.0.0";
    public static final String REFERER = "https://www.bilibili.com";
    public static final MediaType JSON_MEDIA_TYPE = MediaType.parse("application/json; charset=utf-8");

    /** 播放地址接口默认 web_location */
    private static final int DEFAULT_WEB_LOCATION = 1550101;
    private static final int WBI_RETRY_TIMES = 3;
    private static final int[] OE = {
            46, 47, 18, 2, 53, 8, 23, 32, 15, 50, 10, 31, 58, 3, 45, 35,
            27, 43, 5, 49, 33, 9, 42, 19, 29, 28, 14, 39, 12, 38, 41, 13,
            37, 48, 7, 16, 24, 55, 40, 61, 26, 17, 0, 1, 60, 51, 30, 4,
            22, 25, 54, 21, 56, 59, 6, 63, 57, 62, 11, 36, 20, 34, 44, 52
    };

    private static volatile String wbiMixinKey = "";
    private static volatile String buvid3Cache = "";
    private static volatile String buvid4Cache = "";
    private static final Object BUVId_LOCK = new Object();

    private final OkHttpClient httpClient;
    private final OkHttpClient noRedirectClient;
    private final ObjectMapper objectMapper;

    public BilibiliApi() {
        this(new OkHttpClient.Builder()
                .connectTimeout(30, TimeUnit.SECONDS)
                .readTimeout(60, TimeUnit.SECONDS)
                .writeTimeout(60, TimeUnit.SECONDS)
                .build());
    }

    public BilibiliApi(OkHttpClient httpClient) {
        this.httpClient = httpClient;
        // 用于读取 302 等重定向响应自身的 Set-Cookie，必须禁止自动跟随
        this.noRedirectClient = httpClient.newBuilder()
                .followRedirects(false)
                .followSslRedirects(false)
                .build();
        this.objectMapper = new ObjectMapper();
    }

    public ObjectMapper getObjectMapper() {
        return objectMapper;
    }

    /**
     * GET 请求并返回 data / result 字段
     */
    public JsonNode getData(String url, Map<String, Object> params, Credential credential,
                            boolean wbi, boolean wbi2, boolean verify, boolean ignoreCode) {
        return requestData("GET", url, params, null, credential, wbi, wbi2, verify, false, ignoreCode, false);
    }

    /**
     * 通用请求，返回 data / result 字段
     */
    public JsonNode requestData(String method, String url, Map<String, Object> params, Map<String, Object> data,
                                Credential credential, boolean wbi, boolean wbi2, boolean verify,
                                boolean noCsrf, boolean ignoreCode, boolean jsonBody) {
        Credential cred = credential != null ? credential : new Credential();
        String m = method == null ? "GET" : method.toUpperCase(Locale.ROOT);
        for (int attempt = 0; attempt < WBI_RETRY_TIMES; attempt++) {
            try {
                JsonNode resp = callOnce(m, url, params, data, cred, wbi, wbi2, verify, noCsrf, jsonBody);
                return extractData(resp, ignoreCode);
            } catch (BilibiliApiException e) {
                if (e.getCode() == -403 && wbi && attempt < WBI_RETRY_TIMES - 1) {
                    synchronized (BilibiliApi.class) {
                        wbiMixinKey = "";
                    }
                    continue;
                }
                throw e;
            }
        }
        throw new BilibiliApiException(-1, "wbi 重试次数超过上限");
    }

    private JsonNode callOnce(String method, String url, Map<String, Object> params, Map<String, Object> data,
                              Credential cred, boolean wbi, boolean wbi2, boolean verify,
                              boolean noCsrf, boolean jsonBody) {
        Map<String, Object> p = normalizeMap(params);
        Map<String, Object> d = normalizeMap(data);

        if (verify) {
            cred.raiseForNoSessdata();
        }
        if (!"GET".equals(method) && !noCsrf) {
            cred.raiseForNoBiliJct();
        }
        if (wbi2) {
            p = encWbi2(p);
        }
        if (wbi) {
            p = encWbi(p, getWbiMixinKey(cred));
        }
        if (!noCsrf && verify && ("POST".equals(method) || "DELETE".equals(method) || "PATCH".equals(method))) {
            d.put("csrf", cred.getBili_jct());
            d.put("csrf_token", cred.getBili_jct());
        }

        Map<String, String> cookies = buildCookies(cred);
        HttpUrl base = HttpUrl.parse(url);
        if (base == null) {
            throw new BilibiliApiException(-1, "非法 URL: " + url);
        }
        HttpUrl.Builder urlBuilder = base.newBuilder();
        for (Map.Entry<String, Object> entry : p.entrySet()) {
            urlBuilder.addQueryParameter(entry.getKey(), valueToString(entry.getValue()));
        }
        Headers headers = defaultHeaders(cookies, null).build();

        Request.Builder reqBuilder = new Request.Builder().url(urlBuilder.build());
        if ("GET".equals(method) || "HEAD".equals(method)) {
            reqBuilder.headers(headers).get();
        } else {
            RequestBody requestBody;
            if (jsonBody) {
                try {
                    requestBody = RequestBody.create(objectMapper.writeValueAsString(d), JSON_MEDIA_TYPE);
                } catch (IOException e) {
                    throw new BilibiliApiException(-1, "序列化请求体失败", e);
                }
            } else {
                FormBody.Builder fb = new FormBody.Builder();
                for (Map.Entry<String, Object> entry : d.entrySet()) {
                    fb.add(entry.getKey(), valueToString(entry.getValue()));
                }
                requestBody = fb.build();
            }
            reqBuilder.headers(headers).method(method, requestBody);
        }

        BilibiliHttpResponse res = execute(reqBuilder.build());
        if (res.status != 200) {
            throw new BilibiliApiException(res.status, res.body);
        }
        JsonNode json = parseJson(res.body);
        if (json == null) {
            throw new BilibiliApiException(-1, "响应不是合法 JSON: " + res.body);
        }
        return json;
    }

    private JsonNode extractData(JsonNode resp, boolean ignoreCode) {
        JsonNode ok = resp.get("OK");
        if (!ignoreCode) {
            if (ok == null) {
                JsonNode code = resp.get("code");
                if (code == null) {
                    throw new BilibiliApiException(-1, "API 返回数据未含 code 字段: " + resp);
                }
                int codeVal = code.asInt();
                if (codeVal != 0) {
                    String msg = null;
                    if (resp.has("msg") && !resp.get("msg").isNull()) {
                        msg = resp.get("msg").asText();
                    } else if (resp.has("message") && !resp.get("message").isNull()) {
                        msg = resp.get("message").asText();
                    }
                    if (msg == null) {
                        msg = "接口未返回错误信息";
                    }
                    throw new BilibiliApiException(codeVal, msg);
                }
            } else if (ok.asInt() != 1) {
                throw new BilibiliApiException(-1, "API 返回数据 OK 不为 1");
            }
        }
        JsonNode realData = resp;
        if (ok == null) {
            realData = resp.get("data");
            if (realData == null) {
                realData = resp.get("result");
            }
        }
        return realData == null ? NullNode.getInstance() : realData;
    }

    /**
     * 模拟 server.py 的 {"code": 0, "data": result} 包装，兼容旧调用方
     */
    public ObjectNode wrapResult(JsonNode data) {
        ObjectNode wrapper = objectMapper.createObjectNode();
        wrapper.put("code", 0);
        wrapper.set("data", data == null ? NullNode.getInstance() : data);
        return wrapper;
    }

    // ------------------------------------------------------------------ WBI

    private Map<String, Object> encWbi2(Map<String, Object> params) {
        Map<String, Object> p = new LinkedHashMap<>(params);
        String dmRand = "ABCDEFGHIJK";
        ThreadLocalRandom random = ThreadLocalRandom.current();
        int a = random.nextInt(dmRand.length());
        int b = random.nextInt(dmRand.length() - 1);
        if (b >= a) {
            b++;
        }
        int c = random.nextInt(dmRand.length());
        int d = random.nextInt(dmRand.length() - 1);
        if (d >= c) {
            d++;
        }
        p.put("dm_img_list", "[]");
        p.put("dm_img_str", "" + dmRand.charAt(a) + dmRand.charAt(b));
        p.put("dm_cover_img_str", "" + dmRand.charAt(c) + dmRand.charAt(d));
        p.put("dm_img_inter", "{\"ds\":[],\"wh\":[0,0,0],\"of\":[0,0,0]}");
        return p;
    }

    private Map<String, Object> encWbi(Map<String, Object> params, String mixinKey) {
        Map<String, Object> p = new LinkedHashMap<>(params);
        p.remove("w_rid");
        p.put("wts", System.currentTimeMillis() / 1000);
        Object webLocation = p.get("web_location");
        if (webLocation == null || valueToString(webLocation).isEmpty()) {
            p.put("web_location", DEFAULT_WEB_LOCATION);
        }
        List<String> keys = new ArrayList<>(p.keySet());
        Collections.sort(keys);
        StringBuilder ae = new StringBuilder();
        for (String key : keys) {
            if (ae.length() > 0) {
                ae.append('&');
            }
            ae.append(percentEncode(key)).append('=').append(percentEncode(valueToString(p.get(key))));
        }
        p.put("w_rid", md5Hex(ae + mixinKey));
        return p;
    }

    private String getWbiMixinKey(Credential credential) {
        String cached = wbiMixinKey;
        if (!cached.isEmpty()) {
            return cached;
        }
        synchronized (BilibiliApi.class) {
            if (!wbiMixinKey.isEmpty()) {
                return wbiMixinKey;
            }
            Map<String, String> cookies = credential != null ? credential.getCookies() : new LinkedHashMap<>();
            BilibiliHttpResponse res = getWithCookies(
                    "https://api.bilibili.com/x/web-interface/nav",
                    Collections.emptyMap(), cookies, null);
            if (res.status != 200) {
                throw new BilibiliApiException(res.status, "获取 wbi 签名 key 失败: " + res.body);
            }
            JsonNode json = parseJson(res.body);
            if (json == null) {
                throw new BilibiliApiException(-1, "获取 wbi 签名 key 失败: 非法响应");
            }
            JsonNode wbiImg = json.path("data").path("wbi_img");
            String imgUrl = wbiImg.path("img_url").asText("");
            String subUrl = wbiImg.path("sub_url").asText("");
            String ae = splitWbiKey(imgUrl) + splitWbiKey(subUrl);
            StringBuilder le = new StringBuilder();
            for (int i : OE) {
                if (i < ae.length()) {
                    le.append(ae.charAt(i));
                }
            }
            String key = le.substring(0, Math.min(32, le.length()));
            if (key.isEmpty()) {
                throw new BilibiliApiException(-1, "获取 wbi 签名 key 失败: wbi_img 为空");
            }
            wbiMixinKey = key;
            return key;
        }
    }

    private String splitWbiKey(String url) {
        if (url == null) {
            return "";
        }
        int slash = url.lastIndexOf('/');
        String name = slash >= 0 ? url.substring(slash + 1) : url;
        int dot = name.indexOf('.');
        if (dot >= 0) {
            name = name.substring(0, dot);
        }
        return name;
    }

    // ------------------------------------------------------------------ buvid

    /**
     * 获取 buvid3 / buvid4（对应 get_buvid：调用 spi 接口并激活）
     */
    private String[] getBuvid() {
        if (!buvid3Cache.isEmpty() && !buvid4Cache.isEmpty()) {
            return new String[]{buvid3Cache, buvid4Cache};
        }
        synchronized (BUVId_LOCK) {
            if (!buvid3Cache.isEmpty() && !buvid4Cache.isEmpty()) {
                return new String[]{buvid3Cache, buvid4Cache};
            }
            BilibiliHttpResponse res = getWithCookies(
                    "https://api.bilibili.com/x/frontend/finger/spi",
                    Collections.emptyMap(), null, null);
            if (res.status != 200) {
                throw new BilibiliApiException(res.status, "获取 buvid 失败: " + res.body);
            }
            JsonNode json = parseJson(res.body);
            if (json == null) {
                throw new BilibiliApiException(-1, "获取 buvid 失败: 非法响应");
            }
            String b3 = json.path("data").path("b_3").asText("");
            String b4 = json.path("data").path("b_4").asText("");
            if (b3.isEmpty() || b4.isEmpty()) {
                throw new BilibiliApiException(-1, "获取 buvid 失败: " + res.body);
            }
            buvid3Cache = b3;
            buvid4Cache = b4;
            try {
                BuvidActivation.activate(this, b3, b4);
            } catch (Exception e) {
                log.warn("激活 buvid3 / buvid4 失败: {}", e.getMessage());
            }
            return new String[]{b3, b4};
        }
    }

    /**
     * 对应 Credential.get_cookies() + 自动补充 buvid + opus-goback
     */
    public Map<String, String> buildCookies(Credential credential) {
        Credential cred = credential != null ? credential : new Credential();
        Map<String, String> cookies = new LinkedHashMap<>();
        cookies.put("SESSDATA", cred.getSessdata() != null ? cred.getSessdata() : "");
        String b3 = cred.getBuvid3() != null ? cred.getBuvid3() : "";
        String b4 = cred.getBuvid4() != null ? cred.getBuvid4() : "";
        if (b3.isEmpty() || b4.isEmpty()) {
            String[] buvids = getBuvid();
            b3 = buvids[0];
            b4 = buvids[1];
        }
        cookies.put("buvid3", b3);
        cookies.put("buvid4", b4);
        cookies.put("bili_jct", cred.getBili_jct() != null ? cred.getBili_jct() : "");
        cookies.put("ac_time_value", cred.getAcTimeValue() != null ? cred.getAcTimeValue() : "");
        if (cred.hasDedeuserid()) {
            cookies.put("DedeUserID", cred.getDedeuserid());
        }
        cookies.put("opus-goback", "1");
        return cookies;
    }

    // ------------------------------------------------------------------ raw http helpers

    public BilibiliHttpResponse getWithCookies(String url, Map<String, Object> params,
                                               Map<String, String> cookies, Map<String, String> extraHeaders) {
        Request request = buildGetRequest(url, params, cookies, extraHeaders);
        return execute(request);
    }

    /**
     * GET 请求，不自动跟随 3xx 重定向。
     * 扫码登录改版后，SESSDATA 等 Cookie 通过跨域确认链接的 302 响应 Set-Cookie 下发，
     * 自动跟随会丢失中间响应的 Set-Cookie。
     */
    public BilibiliHttpResponse getWithCookiesNoRedirect(String url, Map<String, Object> params,
                                                         Map<String, String> cookies, Map<String, String> extraHeaders) {
        Request request = buildGetRequest(url, params, cookies, extraHeaders);
        return executeWith(noRedirectClient, request);
    }

    private Request buildGetRequest(String url, Map<String, Object> params,
                                    Map<String, String> cookies, Map<String, String> extraHeaders) {
        HttpUrl base = HttpUrl.parse(url);
        if (base == null) {
            throw new BilibiliApiException(-1, "非法 URL: " + url);
        }
        HttpUrl.Builder ub = base.newBuilder();
        if (params != null) {
            for (Map.Entry<String, Object> entry : params.entrySet()) {
                if (entry.getValue() != null) {
                    ub.addQueryParameter(entry.getKey(), valueToString(entry.getValue()));
                }
            }
        }
        return new Request.Builder()
                .url(ub.build())
                .headers(defaultHeaders(cookies, extraHeaders).build())
                .get()
                .build();
    }

    public BilibiliHttpResponse postFormWithCookies(String url, Map<String, Object> data,
                                                    Map<String, String> cookies, Map<String, String> extraHeaders) {
        FormBody.Builder fb = new FormBody.Builder();
        if (data != null) {
            for (Map.Entry<String, Object> entry : data.entrySet()) {
                if (entry.getValue() != null) {
                    fb.add(entry.getKey(), valueToString(entry.getValue()));
                }
            }
        }
        Headers headers = defaultHeaders(cookies, extraHeaders).build();
        Request request = new Request.Builder()
                .url(url)
                .headers(headers)
                .post(fb.build())
                .build();
        return execute(request);
    }

    public BilibiliHttpResponse postJsonWithCookies(String url, String jsonBody,
                                                    Map<String, String> cookies, Map<String, String> extraHeaders) {
        RequestBody body = RequestBody.create(jsonBody, JSON_MEDIA_TYPE);
        Headers headers = defaultHeaders(cookies, extraHeaders).build();
        Request request = new Request.Builder()
                .url(url)
                .headers(headers)
                .post(body)
                .build();
        return execute(request);
    }

    private Headers.Builder defaultHeaders(Map<String, String> cookies, Map<String, String> extraHeaders) {
        Headers.Builder hb = new Headers.Builder();
        hb.set("User-Agent", USER_AGENT);
        hb.set("Referer", REFERER);
        String cookieHeader = cookieHeader(cookies);
        if (cookieHeader != null && !cookieHeader.isEmpty()) {
            hb.set("Cookie", cookieHeader);
        }
        if (extraHeaders != null) {
            for (Map.Entry<String, String> entry : extraHeaders.entrySet()) {
                if (entry.getValue() != null) {
                    hb.set(entry.getKey(), entry.getValue());
                }
            }
        }
        return hb;
    }

    private String cookieHeader(Map<String, String> cookies) {
        if (cookies == null || cookies.isEmpty()) {
            return null;
        }
        StringBuilder sb = new StringBuilder();
        for (Map.Entry<String, String> entry : cookies.entrySet()) {
            if (entry.getKey() == null) {
                continue;
            }
            if (sb.length() > 0) {
                sb.append("; ");
            }
            sb.append(entry.getKey()).append('=').append(entry.getValue() == null ? "" : entry.getValue());
        }
        return sb.toString();
    }

    public BilibiliHttpResponse execute(Request request) {
        return executeWith(httpClient, request);
    }

    private BilibiliHttpResponse executeWith(OkHttpClient client, Request request) {
        try (Response response = client.newCall(request).execute()) {
            String body = response.body() != null ? response.body().string() : "";
            return new BilibiliHttpResponse(response.code(), body, response.headers(), response.request().url());
        } catch (IOException e) {
            throw new BilibiliApiException(-1, "网络请求失败: " + e.getMessage(), e);
        }
    }

    public JsonNode parseJson(String text) {
        if (text == null || text.isEmpty()) {
            return null;
        }
        try {
            return objectMapper.readTree(text);
        } catch (Exception e) {
            return null;
        }
    }

    // ------------------------------------------------------------------ utils

    private Map<String, Object> normalizeMap(Map<String, Object> source) {
        Map<String, Object> result = new LinkedHashMap<>();
        if (source == null) {
            return result;
        }
        for (Map.Entry<String, Object> entry : source.entrySet()) {
            Object value = entry.getValue();
            if (value == null) {
                continue;
            }
            if (value instanceof Boolean bool) {
                result.put(entry.getKey(), bool ? 1 : 0);
            } else {
                result.put(entry.getKey(), value);
            }
        }
        return result;
    }

    private static String valueToString(Object value) {
        if (value == null) {
            return "";
        }
        if (value instanceof Boolean bool) {
            return bool ? "True" : "False";
        }
        return String.valueOf(value);
    }

    /**
     * 对应 Python urllib.parse.quote_plus（UTF-8）
     */
    public static String percentEncode(String value) {
        byte[] bytes = value.getBytes(StandardCharsets.UTF_8);
        StringBuilder sb = new StringBuilder(bytes.length);
        for (byte b : bytes) {
            int c = b & 0xFF;
            if ((c >= 'a' && c <= 'z') || (c >= 'A' && c <= 'Z') || (c >= '0' && c <= '9')
                    || c == '_' || c == '.' || c == '-' || c == '~') {
                sb.append((char) c);
            } else if (c == ' ') {
                sb.append('+');
            } else {
                sb.append('%');
                sb.append(Character.toUpperCase(Character.forDigit((c >> 4) & 0xF, 16)));
                sb.append(Character.toUpperCase(Character.forDigit(c & 0xF, 16)));
            }
        }
        return sb.toString();
    }

    public static String md5Hex(String text) {
        try {
            MessageDigest md = MessageDigest.getInstance("MD5");
            byte[] digest = md.digest(text.getBytes(StandardCharsets.UTF_8));
            StringBuilder sb = new StringBuilder(digest.length * 2);
            for (byte b : digest) {
                sb.append(Character.forDigit((b >> 4) & 0xF, 16));
                sb.append(Character.forDigit(b & 0xF, 16));
            }
            return sb.toString();
        } catch (NoSuchAlgorithmException e) {
            throw new IllegalStateException(e);
        }
    }
}
