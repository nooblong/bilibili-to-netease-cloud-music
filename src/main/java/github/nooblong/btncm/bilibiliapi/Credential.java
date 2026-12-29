package github.nooblong.btncm.bilibiliapi;

import lombok.Getter;
import lombok.Setter;

import java.nio.charset.StandardCharsets;
import java.util.LinkedHashMap;
import java.util.Locale;
import java.util.Map;

/**
 * 凭据类，对应 bilibili_api.utils.network.Credential
 */
@Getter
@Setter
public class Credential {
    private String sessdata;
    private String bili_jct;
    private String buvid3;
    private String buvid4;
    private String dedeuserid;
    private String ac_time_value;
    private String proxy;

    public Credential() {
    }

    public Credential(String sessdata, String bili_jct, String buvid3, String buvid4,
                      String dedeuserid, String ac_time_value) {
        this.sessdata = normalizeSessdata(sessdata);
        this.bili_jct = bili_jct;
        this.buvid3 = buvid3;
        this.buvid4 = buvid4;
        this.dedeuserid = dedeuserid;
        this.ac_time_value = ac_time_value;
    }

    /**
     * 从数据库中的 cookie map 构建凭据（大小写不敏感）
     */
    public static Credential fromMap(Map<String, String> map) {
        Credential c = new Credential();
        if (map == null || map.isEmpty()) {
            return c;
        }
        for (Map.Entry<String, String> entry : map.entrySet()) {
            if (entry.getKey() == null || entry.getValue() == null) {
                continue;
            }
            String key = entry.getKey().trim().toLowerCase(Locale.ROOT);
            String value = entry.getValue();
            switch (key) {
                case "sessdata" -> c.sessdata = normalizeSessdata(value);
                case "bili_jct" -> c.bili_jct = value;
                case "buvid3" -> c.buvid3 = value;
                case "buvid4" -> c.buvid4 = value;
                case "dedeuserid" -> c.dedeuserid = value;
                case "ac_time_value" -> c.ac_time_value = value;
                case "proxy" -> c.proxy = value;
                default -> {
                }
            }
        }
        return c;
    }

    /**
     * 对应 Python Credential.__init__ 中对 sessdata 的 quote 处理
     */
    public static String normalizeSessdata(String sessdata) {
        if (sessdata == null) {
            return null;
        }
        if (sessdata.contains("%")) {
            return sessdata;
        }
        return quote(sessdata);
    }

    /**
     * urllib.parse.quote(value)（默认 safe='/'）
     */
    private static String quote(String value) {
        byte[] bytes = value.getBytes(StandardCharsets.UTF_8);
        StringBuilder sb = new StringBuilder(bytes.length);
        for (byte b : bytes) {
            int c = b & 0xFF;
            if ((c >= 'a' && c <= 'z') || (c >= 'A' && c <= 'Z') || (c >= '0' && c <= '9')
                    || c == '_' || c == '.' || c == '-' || c == '~' || c == '/') {
                sb.append((char) c);
            } else {
                sb.append('%');
                sb.append(Character.toUpperCase(Character.forDigit((c >> 4) & 0xF, 16)));
                sb.append(Character.toUpperCase(Character.forDigit(c & 0xF, 16)));
            }
        }
        return sb.toString();
    }

    /**
     * 对应 Credential.get_cookies()
     */
    public Map<String, String> getCookies() {
        Map<String, String> cookies = new LinkedHashMap<>();
        cookies.put("SESSDATA", sessdata != null ? sessdata : "");
        cookies.put("buvid3", buvid3 != null ? buvid3 : "");
        cookies.put("buvid4", buvid4 != null ? buvid4 : "");
        cookies.put("bili_jct", bili_jct != null ? bili_jct : "");
        cookies.put("ac_time_value", ac_time_value != null ? ac_time_value : "");
        if (dedeuserid != null && !dedeuserid.isEmpty()) {
            cookies.put("DedeUserID", dedeuserid);
        }
        return cookies;
    }

    public boolean hasSessdata() {
        return sessdata != null && !sessdata.isEmpty();
    }

    public boolean hasBiliJct() {
        return bili_jct != null && !bili_jct.isEmpty();
    }

    public boolean hasDedeuserid() {
        return dedeuserid != null && !dedeuserid.isEmpty();
    }

    public boolean hasAcTimeValue() {
        return ac_time_value != null && !ac_time_value.isEmpty();
    }

    public String getAcTimeValue() {
        return ac_time_value;
    }

    public void raiseForNoSessdata() {
        if (!hasSessdata()) {
            throw new BilibiliApiException(-1, "未提供 SESSDATA（sessdata）");
        }
    }

    public void raiseForNoBiliJct() {
        if (!hasBiliJct()) {
            throw new BilibiliApiException(-1, "未提供 bili_jct");
        }
    }

    public void raiseForNoAcTimeValue() {
        if (!hasAcTimeValue()) {
            throw new BilibiliApiException(-1, "未提供 ac_time_value");
        }
    }
}
