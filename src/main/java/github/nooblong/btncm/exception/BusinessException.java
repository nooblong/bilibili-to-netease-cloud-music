package github.nooblong.btncm.exception;

import org.springframework.http.HttpStatus;

/**
 * 可预期的业务异常，携带 HTTP 状态码与面向用户的提示信息。
 */
public class BusinessException extends RuntimeException {

    private final HttpStatus status;

    public BusinessException(String message) {
        this(HttpStatus.BAD_REQUEST, message);
    }

    public BusinessException(HttpStatus status, String message) {
        super(message);
        this.status = status;
    }

    public HttpStatus getStatus() {
        return status;
    }
}
