package github.nooblong.btncm.netmusicapi;

import com.fasterxml.jackson.databind.JsonNode;
import okhttp3.Cookie;

import java.util.List;

/**
 * 一次接口调用的响应体以及响应头中下发的 Set-Cookie。
 */
record NeteaseResponse(JsonNode body, List<Cookie> cookies) {
}
