package github.nooblong.btncm.bilibiliapi;

/**
 * av 号与 BV 号互转，移植自 bilibili_api.utils.aid_bvid_transformer
 */
public class AidBvidConverter {
    private static final long XOR_CODE = 23442827791579L;
    private static final long MASK_CODE = 2251799813685247L;
    private static final long MAX_AID = 1L << 51;
    private static final String TABLE = "FcwAPNKTMug3GV5Lj7EJnHpWsx4tb8haYeviqBz6rkCy12mUSDQX9RdoZf";
    private static final int BASE = 58;
    private static final int BV_LEN = 12;

    public static long bvid2aid(String bvid) {
        if (bvid == null || bvid.length() != BV_LEN) {
            throw new BilibiliApiException(-1, "bvid 提供错误: " + bvid);
        }
        char[] chars = bvid.toCharArray();
        swap(chars, 3, 9);
        swap(chars, 4, 7);
        long tmp = 0;
        for (int i = 3; i < chars.length; i++) {
            int idx = TABLE.indexOf(chars[i]);
            if (idx < 0) {
                throw new BilibiliApiException(-1, "bvid 提供错误: " + bvid);
            }
            tmp = tmp * BASE + idx;
        }
        return (tmp & MASK_CODE) ^ XOR_CODE;
    }

    public static String aid2bvid(long aid) {
        char[] chars = "BV1000000000".toCharArray();
        int bvIdx = BV_LEN - 1;
        long tmp = (MAX_AID | aid) ^ XOR_CODE;
        while (tmp != 0) {
            chars[bvIdx] = TABLE.charAt((int) (tmp % BASE));
            tmp /= BASE;
            bvIdx--;
        }
        swap(chars, 3, 9);
        swap(chars, 4, 7);
        return new String(chars);
    }

    private static void swap(char[] arr, int i, int j) {
        char t = arr[i];
        arr[i] = arr[j];
        arr[j] = t;
    }
}
