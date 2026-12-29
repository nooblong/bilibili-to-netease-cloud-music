package github.nooblong.btncm.bilibiliapi;

/**
 * bilibili-api 移植版异常
 */
public class BilibiliApiException extends RuntimeException {
    private final int code;

    public BilibiliApiException(int code, String message) {
        super(message);
        this.code = code;
    }

    public BilibiliApiException(int code, String message, Throwable cause) {
        super(message, cause);
        this.code = code;
    }

    public int getCode() {
        return code;
    }
}
