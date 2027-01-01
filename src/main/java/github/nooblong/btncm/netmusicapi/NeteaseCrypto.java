package github.nooblong.btncm.netmusicapi;

import javax.crypto.Cipher;
import javax.crypto.spec.IvParameterSpec;
import javax.crypto.spec.SecretKeySpec;
import java.math.BigInteger;
import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.security.SecureRandom;
import java.util.Base64;

/**
 * 网易云 weapi / eapi 加密，独立实现，不依赖项目内其他工具类。
 */
final class NeteaseCrypto {

    private static final String PRESET_KEY = "0CoJUm6Qyw8W8jud";
    private static final String PUB_KEY = "010001";
    private static final String MODULUS = "00e0b509f6259df8642dbc35662901477df22677ec152b5ff68ace615bb7b725152b3ab17a876aea8a5aa76d2e417629ec4ee341f56135fccf695280104e0312ecbda92557c93870114af6c9d05c4f7f0c3685b7a46bee255932575cce10b424d813cfe4875d3e82047b97ddef52741d546b8e289dc6935b3ece0462db0a22b8e7";
    private static final String IV = "0102030405060708";
    private static final String EAPI_KEY = "e82ckenh8dichen8";
    private static final String KEY_CHARS = "abcdefghijklmnopqrstuvwxyzABCDEFGHIJKLMNOPQRSTUVWXYZ0123456789";
    private static final SecureRandom RANDOM = new SecureRandom();

    private NeteaseCrypto() {
    }

    static String eapiEncrypt(String url, String content) {
        String message = "nobody" + url + "use" + content + "md5forencrypt";
        String digest = md5Hex(message);
        String data = url + "-36cd479b6b5-" + content + "-36cd479b6b5-" + digest;
        return aesEncrypt(data, EAPI_KEY, true, "").toUpperCase();
    }

    static String[] weapiEncrypt(String content) {
        String key = randomKey();
        String encText = aesEncrypt(aesEncrypt(content, PRESET_KEY, false, IV), key, false, IV);
        String encSecKey = rsaEncrypt(key);
        return new String[]{encText, encSecKey};
    }

    private static String randomKey() {
        StringBuilder key = new StringBuilder(16);
        for (int i = 0; i < 16; i++) {
            key.append(KEY_CHARS.charAt(RANDOM.nextInt(KEY_CHARS.length())));
        }
        return key.toString();
    }

    private static String aesEncrypt(String content, String key, boolean ecb, String iv) {
        try {
            Cipher cipher = Cipher.getInstance(ecb ? "AES/ECB/PKCS5Padding" : "AES/CBC/PKCS5Padding");
            SecretKeySpec keySpec = new SecretKeySpec(key.getBytes(StandardCharsets.UTF_8), "AES");
            if (ecb) {
                cipher.init(Cipher.ENCRYPT_MODE, keySpec);
            } else {
                cipher.init(Cipher.ENCRYPT_MODE, keySpec, new IvParameterSpec(iv.getBytes(StandardCharsets.UTF_8)));
            }
            byte[] encrypted = cipher.doFinal(content.getBytes(StandardCharsets.UTF_8));
            return ecb ? hex(encrypted, false) : Base64.getEncoder().encodeToString(encrypted);
        } catch (Exception e) {
            throw new RuntimeException("AES 加密失败", e);
        }
    }

    private static String rsaEncrypt(String text) {
        String reversed = new StringBuilder(text).reverse().toString();
        BigInteger textInt = new BigInteger(strToHex(reversed), 16);
        BigInteger exponent = new BigInteger(PUB_KEY, 16);
        BigInteger modulus = new BigInteger(MODULUS, 16);
        String hex = textInt.modPow(exponent, modulus).toString(16);
        StringBuilder sb = new StringBuilder(hex);
        while (sb.length() < 256) {
            sb.insert(0, "0");
        }
        return sb.toString();
    }

    private static String strToHex(String s) {
        StringBuilder sb = new StringBuilder();
        for (int i = 0; i < s.length(); i++) {
            sb.append(Integer.toHexString(s.charAt(i)));
        }
        return sb.toString();
    }

    private static String md5Hex(String content) {
        try {
            MessageDigest md5 = MessageDigest.getInstance("MD5");
            return hex(md5.digest(content.getBytes(StandardCharsets.UTF_8)), false);
        } catch (Exception e) {
            throw new RuntimeException("MD5 计算失败", e);
        }
    }

    private static String hex(byte[] bytes, boolean upperCase) {
        String digits = upperCase ? "0123456789ABCDEF" : "0123456789abcdef";
        StringBuilder sb = new StringBuilder(bytes.length * 2);
        for (byte b : bytes) {
            sb.append(digits.charAt((b >> 4) & 0xF));
            sb.append(digits.charAt(b & 0xF));
        }
        return sb.toString();
    }
}
