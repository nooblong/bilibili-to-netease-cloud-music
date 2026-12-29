package github.nooblong.btncm.exception;

/**
 * 未登录或登录态失效异常，统一返回 401。
 */
public class AuthException extends RuntimeException {

    public AuthException() {
        super("未登录");
    }

    public AuthException(String message) {
        super(message);
    }

    public AuthException(String message, Throwable cause) {
        super(message, cause);
    }
}
