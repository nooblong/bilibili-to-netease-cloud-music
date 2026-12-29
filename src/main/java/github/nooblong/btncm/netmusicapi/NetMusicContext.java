package github.nooblong.btncm.netmusicapi;

import okhttp3.OkHttpClient;

import java.util.ArrayList;
import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/**
 * 一次网易云 API 调用所需的上下文：用户 Cookie、OkHttpClient 以及本次响应下发的 Cookie。
 */
public class NetMusicContext {

    private final Map<String, String> cookies;
    private final OkHttpClient client;
    private final List<okhttp3.Cookie> responseCookies;

    public NetMusicContext(Map<String, String> cookies, OkHttpClient client) {
        this(cookies, client, new ArrayList<>());
    }

    public NetMusicContext(Map<String, String> cookies, OkHttpClient client, List<okhttp3.Cookie> responseCookies) {
        this.cookies = cookies == null ? Collections.emptyMap() : new LinkedHashMap<>(cookies);
        this.client = client;
        this.responseCookies = responseCookies == null ? new ArrayList<>() : responseCookies;
    }

    public Map<String, String> getCookies() {
        return cookies;
    }

    public OkHttpClient getClient() {
        return client;
    }

    public List<okhttp3.Cookie> getResponseCookies() {
        return responseCookies;
    }
}
