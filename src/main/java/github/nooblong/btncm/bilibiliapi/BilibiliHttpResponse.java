package github.nooblong.btncm.bilibiliapi;

import okhttp3.Headers;
import okhttp3.HttpUrl;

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
}
