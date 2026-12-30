package github.nooblong.btncm.utils;

import cn.hutool.core.util.StrUtil;
import com.fasterxml.jackson.core.JsonProcessingException;
import com.fasterxml.jackson.core.type.TypeReference;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.fasterxml.jackson.databind.node.ObjectNode;
import jakarta.annotation.Nonnull;
import lombok.extern.slf4j.Slf4j;
import okhttp3.Cookie;

import java.util.Arrays;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.stream.Collectors;

/**
 * java工具
 */
@Slf4j
public class CommonUtil {

    /**
     * net_cookies JSON 中保存网易云 Cookie 过期时间的保留字段（毫秒时间戳），不会作为 Cookie 发送
     */
    public static final String NETEASE_COOKIE_EXPIRE_KEY = "__netease_cookie_expire_at";

    public static String processString(String input) {
        if (StrUtil.isBlank(input)) {
            return "";
        }
        String[] lines = input.split("\\r?\\n");
        if (lines.length <= 5000) {
            return input; // 不超过 5000 行，返回全部字符串
        } else {
            StringBuilder result = new StringBuilder();
            for (int i = lines.length - 19; i < lines.length; i++) {
                result.append(lines[i]).append("\n");
            }
            return result.toString();
        }
    }

    // 将字符串转换为 List<String>，去除空格和空项
    public static List<String> toList(String str) {
        if (str == null || str.isEmpty()) {
            return List.of(); // 返回空列表
        }
        return Arrays.stream(str.split(","))
                .map(String::trim) // 去除多余空格
                .filter(s -> !s.isEmpty()) // 过滤空字符串
                .collect(Collectors.toList());
    }

    // 将 List<String> 转换为逗号分隔的字符串
    public static String toCommaSeparatedString(List<String> list) {
        if (list == null || list.isEmpty()) {
            return "";
        }
        return list.stream()
                .map(String::trim)
                .filter(s -> !s.isEmpty())
                .collect(Collectors.joining(","));
    }

    public static ObjectNode cookieListToObjectNode(List<Cookie> cookieList) {
        ObjectMapper objectMapper = new ObjectMapper();
        ObjectNode objectNode = objectMapper.createObjectNode();
        for (Cookie cookie : cookieList) {
            if (StrUtil.isNotBlank(cookie.value())) {
                objectNode.put(cookie.name(), cookie.value());
            }
        }
        return objectNode;
    }

    /**
     * 从响应 Set-Cookie 中解析网易云登录 Cookie 的过期时间（毫秒时间戳）。
     * 优先取最关键的 MUSIC_U，其次取存在过期时间且最晚的那个 Cookie；会话 Cookie 返回 null。
     */
    public static Long extractCookieExpireAt(List<Cookie> cookieList) {
        if (cookieList == null || cookieList.isEmpty()) {
            return null;
        }
        Long fallback = null;
        for (Cookie cookie : cookieList) {
            long expiresAt = cookie.expiresAt();
            if (expiresAt <= 0 || expiresAt == Long.MAX_VALUE) {
                continue;
            }
            if ("MUSIC_U".equals(cookie.name())) {
                return expiresAt;
            }
            if (fallback == null || expiresAt > fallback) {
                fallback = expiresAt;
            }
        }
        return fallback;
    }

    @Nonnull
    public static Map<String, String> convertJsonToMap(String json) {
        if (json.isBlank()) {
            return new HashMap<>();
        }
        ObjectMapper objectMapper = new ObjectMapper();
        try {
            return objectMapper.readValue(json, new TypeReference<>() {
            });
        } catch (JsonProcessingException e) {
            log.error("字符串转json失败: ", e);
            return new HashMap<>();
        }
    }

    public static int parseStrTime(String strTime) {
        // 00:23  01:26
        // 拆分时分秒
        String[] timeParts = strTime.split(":");
        int hours = 0;
        int minutes = 0;
        int seconds = 0;

        if (timeParts.length == 2) {
            minutes = Integer.parseInt(timeParts[0]);
            seconds = Integer.parseInt(timeParts[1]);
        } else if (timeParts.length == 3) {
            hours = Integer.parseInt(timeParts[0]);
            minutes = Integer.parseInt(timeParts[1]);
            seconds = Integer.parseInt(timeParts[2]);
        }

        // 计算总秒数
        return (hours * 60 * 60) + (minutes * 60) + seconds;
    }
}
