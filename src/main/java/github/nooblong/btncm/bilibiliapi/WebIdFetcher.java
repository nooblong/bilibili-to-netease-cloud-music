package github.nooblong.btncm.bilibiliapi;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;

import java.net.URLDecoder;
import java.nio.charset.StandardCharsets;
import java.util.Base64;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;

/**
 * 移植自 bilibili_api.utils.user_render_data + initial_state
 * 从用户动态页中提取 w_webid（access_id）
 */
public class WebIdFetcher {
    private static final String[] PATTERNS = {
            "window.__INITIAL_STATE__=",
            "window.__initialState = JSON.parse(\"",
            "window.__initialState = ",
            "<script id=\"__NEXT_DATA__\" type=\"application/json\">",
            "<script id=\"__RENDER_DATA__\" type=\"application/json\">",
            "<script>window._render_data_ = "
    };

    private final BilibiliApi api;
    private final ObjectMapper objectMapper;
    private final Map<String, CacheEntry> cache = new ConcurrentHashMap<>();

    public WebIdFetcher(BilibiliApi api) {
        this.api = api;
        this.objectMapper = api.getObjectMapper();
    }

    public String getAccessId(String uid, Credential credential) {
        String url = "https://space.bilibili.com/" + uid + "/dynamic";
        long now = System.currentTimeMillis() / 1000;
        CacheEntry entry = cache.get(url);
        if (entry != null && entry.expireAt > now) {
            return entry.accessId;
        }
        Map<String, String> cookies = api.buildCookies(credential);
        BilibiliHttpResponse res = api.getWithCookies(url, Map.of(), cookies, null);
        if (res.status != 200) {
            throw new BilibiliApiException(res.status, "获取 w_webid 失败: HTTP " + res.status);
        }
        JsonNode state = parseInitialState(res.body);
        if (state == null) {
            return null;
        }
        String accessId = findAccessId(state);
        if (accessId == null || accessId.isEmpty()) {
            return null;
        }
        long expireAt = now + 300;
        try {
            String[] parts = accessId.split("\\.");
            if (parts.length >= 2) {
                byte[] payloadBytes = Base64.getUrlDecoder().decode(parts[1]);
                JsonNode payload = objectMapper.readTree(payloadBytes);
                if (payload != null) {
                    long iat = payload.path("iat").asLong(0);
                    long ttl = payload.path("ttl").asLong(0);
                    if (iat > 0 && ttl > 0) {
                        expireAt = iat + ttl;
                    }
                }
            }
        } catch (Exception ignored) {
            // JWT 解析失败时使用默认 5 分钟缓存
        }
        cache.put(url, new CacheEntry(accessId, expireAt));
        return accessId;
    }

    private JsonNode parseInitialState(String content) {
        int pos = -1;
        for (String pattern : PATTERNS) {
            int idx = content.indexOf(pattern);
            if (idx != -1) {
                pos = idx + pattern.length();
                break;
            }
        }
        if (pos == -1) {
            return null;
        }
        String detected = content.substring(pos).strip();
        if (detected.startsWith("{\\\"")) {
            detected = detected.replace("\\\"", "\"");
        }
        try {
            return objectMapper.readTree(detected);
        } catch (Exception e) {
            if (detected.startsWith("%7B") || detected.startsWith("%7b")) {
                try {
                    String decoded = URLDecoder.decode(detected, StandardCharsets.UTF_8);
                    return objectMapper.readTree(decoded);
                } catch (Exception ignored) {
                    return null;
                }
            }
            return null;
        }
    }

    private String findAccessId(JsonNode node) {
        if (node == null) {
            return null;
        }
        if (node.isObject()) {
            JsonNode idNode = node.get("access_id");
            if (idNode != null && idNode.isTextual()) {
                return idNode.asText();
            }
            var fields = node.fields();
            while (fields.hasNext()) {
                Map.Entry<String, JsonNode> entry = fields.next();
                String found = findAccessId(entry.getValue());
                if (found != null) {
                    return found;
                }
            }
        } else if (node.isArray()) {
            for (JsonNode child : node) {
                String found = findAccessId(child);
                if (found != null) {
                    return found;
                }
            }
        }
        return null;
    }

    private static class CacheEntry {
        final String accessId;
        final long expireAt;

        CacheEntry(String accessId, long expireAt) {
            this.accessId = accessId;
            this.expireAt = expireAt;
        }
    }
}
