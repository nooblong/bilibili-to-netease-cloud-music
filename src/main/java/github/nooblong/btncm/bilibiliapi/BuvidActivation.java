package github.nooblong.btncm.bilibiliapi;

import com.fasterxml.jackson.databind.JsonNode;
import lombok.extern.slf4j.Slf4j;

import java.io.InputStream;
import java.nio.ByteBuffer;
import java.nio.ByteOrder;
import java.nio.charset.StandardCharsets;
import java.util.LinkedHashMap;
import java.util.Map;
import java.util.concurrent.ThreadLocalRandom;

/**
 * 移植自 bilibili_api.utils.network 中 buvid 激活逻辑（ExClimbWuzhi）
 */
@Slf4j
public class BuvidActivation {
    private static final String PAYLOAD_RESOURCE = "bilibiliapi/active_payload.json";
    private static volatile String payloadTemplate;

    public static void activate(BilibiliApi api, String buvid3, String buvid4) {
        String template = loadTemplate();
        if (template == null) {
            log.warn("未找到 buvid 激活模板资源: {}", PAYLOAD_RESOURCE);
            return;
        }
        long now = System.currentTimeMillis();
        String uuid = genUuidInfoc(now);
        String payload = template
                .replace("1234567890123", String.valueOf(now))
                .replace("UUIDPLACEHOLDER", uuid);
        String buvidFp = genBuvidFp(payload, 31);

        Map<String, String> cookies = new LinkedHashMap<>();
        cookies.put("buvid3", buvid3);
        cookies.put("buvid4", buvid4);
        cookies.put("buvid_fp", buvidFp);
        cookies.put("_uuid", uuid);

        BilibiliHttpResponse res = api.postJsonWithCookies(
                "https://api.bilibili.com/x/internal/gaia-gateway/ExClimbWuzhi",
                payload, cookies, null);
        if (res.status != 200) {
            throw new BilibiliApiException(res.status, "激活 buvid 失败: " + res.body);
        }
        JsonNode json = api.parseJson(res.body);
        if (json == null) {
            throw new BilibiliApiException(-1, "激活 buvid 失败: 非法响应");
        }
        int code = json.path("code").asInt(-1);
        if (code != 0) {
            throw new BilibiliApiException(code, "激活 buvid 失败: " + json.path("message").asText(json.path("msg").asText("")));
        }
    }

    private static String loadTemplate() {
        if (payloadTemplate != null) {
            return payloadTemplate;
        }
        synchronized (BuvidActivation.class) {
            if (payloadTemplate != null) {
                return payloadTemplate;
            }
            try (InputStream in = BuvidActivation.class.getClassLoader().getResourceAsStream(PAYLOAD_RESOURCE)) {
                if (in == null) {
                    return null;
                }
                payloadTemplate = new String(in.readAllBytes(), StandardCharsets.UTF_8);
                return payloadTemplate;
            } catch (Exception e) {
                log.warn("读取 buvid 激活模板失败: {}", e.getMessage());
                return null;
            }
        }
    }

    private static String genUuidInfoc(long millis) {
        String alphabet = "123456789ABCDEF";
        int[] parts = {8, 4, 4, 4, 12};
        ThreadLocalRandom random = ThreadLocalRandom.current();
        StringBuilder sb = new StringBuilder();
        for (int i = 0; i < parts.length; i++) {
            if (i > 0) {
                sb.append('-');
            }
            for (int j = 0; j < parts[i]; j++) {
                int idx = random.nextInt(16);
                // 对应 Python mp = list("123456789ABCDEF") + ["10"]
                if (idx == 15) {
                    sb.append("10");
                } else {
                    sb.append(alphabet.charAt(idx));
                }
            }
        }
        long t = millis % 100000;
        String tStr = String.valueOf(t);
        sb.append(tStr);
        for (int i = tStr.length(); i < 5; i++) {
            sb.append('0');
        }
        sb.append("infoc");
        return sb.toString();
    }

    private static String genBuvidFp(String key, int seed) {
        byte[] data = key.getBytes(StandardCharsets.US_ASCII);
        long[] m = murmur3X64_128(data, seed);
        return Long.toHexString(m[0]) + Long.toHexString(m[1]);
    }

    private static long[] murmur3X64_128(byte[] data, long seed) {
        final long C1 = 0x87C37B91114253D5L;
        final long C2 = 0x4CF5AD432745937FL;
        final long C3 = 0x52DCE729L;
        final long C4 = 0x38495AB5L;
        final int R1 = 27, R2 = 31, R3 = 33;
        final long M = 5;

        long h1 = seed;
        long h2 = seed;
        int offset = 0;
        int len = data.length;

        while (true) {
            int remaining = len - offset;
            if (remaining >= 16) {
                long k1 = readLongLE(data, offset);
                long k2 = readLongLE(data, offset + 8);
                h1 ^= Long.rotateLeft(k1 * C1, R2) * C2;
                h1 = (Long.rotateLeft(h1, R1) + h2) * M + C3;
                h2 ^= Long.rotateLeft(k2 * C2, R3) * C1;
                h2 = (Long.rotateLeft(h2, R2) + h1) * M + C4;
                offset += 16;
            } else if (remaining == 0) {
                return finalize128(h1, h2, len);
            } else {
                long k1 = 0;
                long k2 = 0;
                int r = remaining;
                if (r >= 15) k2 ^= ((long) data[offset + 14] & 0xFF) << 48;
                if (r >= 14) k2 ^= ((long) data[offset + 13] & 0xFF) << 40;
                if (r >= 13) k2 ^= ((long) data[offset + 12] & 0xFF) << 32;
                if (r >= 12) k2 ^= ((long) data[offset + 11] & 0xFF) << 24;
                if (r >= 11) k2 ^= ((long) data[offset + 10] & 0xFF) << 16;
                if (r >= 10) k2 ^= ((long) data[offset + 9] & 0xFF) << 8;
                if (r >= 9) {
                    k2 ^= ((long) data[offset + 8] & 0xFF);
                    k2 = Long.rotateLeft(k2 * C2, R3) * C1;
                    h2 ^= k2;
                }
                if (r >= 8) k1 ^= ((long) data[offset + 7] & 0xFF) << 56;
                if (r >= 7) k1 ^= ((long) data[offset + 6] & 0xFF) << 48;
                if (r >= 6) k1 ^= ((long) data[offset + 5] & 0xFF) << 40;
                if (r >= 5) k1 ^= ((long) data[offset + 4] & 0xFF) << 32;
                if (r >= 4) k1 ^= ((long) data[offset + 3] & 0xFF) << 24;
                if (r >= 3) k1 ^= ((long) data[offset + 2] & 0xFF) << 16;
                if (r >= 2) k1 ^= ((long) data[offset + 1] & 0xFF) << 8;
                if (r >= 1) k1 ^= ((long) data[offset] & 0xFF);
                k1 = Long.rotateLeft(k1 * C1, R2) * C2;
                h1 ^= k1;
                offset += r;
            }
        }
    }

    private static long[] finalize128(long h1, long h2, int len) {
        final long C1 = 0xFF51AFD7ED558CCDL;
        final long C2 = 0xC4CEB9FE1A85EC53L;
        final int R = 33;
        h1 ^= len;
        h2 ^= len;
        h1 += h2;
        h2 += h1;
        h1 = fmix64(h1, C1, C2, R);
        h2 = fmix64(h2, C1, C2, R);
        h1 += h2;
        h2 += h1;
        return new long[]{h1, h2};
    }

    private static long fmix64(long k, long c1, long c2, int r) {
        k ^= k >>> r;
        k *= c1;
        k ^= k >>> r;
        k *= c2;
        k ^= k >>> r;
        return k;
    }

    private static long readLongLE(byte[] data, int offset) {
        return ByteBuffer.wrap(data, offset, 8).order(ByteOrder.LITTLE_ENDIAN).getLong();
    }
}
