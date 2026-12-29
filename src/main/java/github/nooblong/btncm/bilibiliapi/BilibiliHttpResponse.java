package github.nooblong.btncm.bilibiliapi;

import okhttp3.Headers;
import okhttp3.HttpUrl;

import java.util.LinkedHashMap;
import java.util.Map;

/**
 * 底层 HTTP 响应封装
 */
public class BilibiliHttpResponse {
    public final int status;
    public final String body;
    public final Headers headers;
    public final HttpUrl url;

    public BilibiliHttpResponse(int status, String body, Headers headers, HttpUrl url) {
        this.status = status;
        this.body = body;
        this.headers = headers;
        this.url = url;
    }

    /**
     * 解析响应头里的所有 Set-Cookie，返回 name -> value。
     * OkHttp 的 Headers.values 会保留多条 Set-Cookie，无需按逗号拆分（Expires 中本身带逗号）。
     */
    public Map<String, String> setCookies() {
        Map<String, String> cookies = new LinkedHashMap<>();
        if (headers == null) {
            return cookies;
        }
        for (String header : headers.values("Set-Cookie")) {
            String pair = header;
            int semi = pair.indexOf(';');
            if (semi >= 0) {
                pair = pair.substring(0, semi);
            }
            int eq = pair.indexOf('=');
            if (eq <= 0) {
                continue;
            }
            String name = pair.substring(0, eq).trim();
            String value = pair.substring(eq + 1).trim();
            if (value.length() >= 2 && value.startsWith("\"") && value.endsWith("\"")) {
                value = value.substring(1, value.length() - 1);
            }
            if (!name.isEmpty()) {
                cookies.put(name, value);
            }
        }
        return cookies;
    }

    public String setCookie(String name) {
        return setCookies().get(name);
    }
}
