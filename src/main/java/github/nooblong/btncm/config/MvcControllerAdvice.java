package github.nooblong.btncm.config;

import cn.hutool.core.exceptions.ValidateException;
import github.nooblong.btncm.entity.Result;
import github.nooblong.btncm.exception.AuthException;
import github.nooblong.btncm.exception.BusinessException;
import lombok.extern.slf4j.Slf4j;
import org.springframework.dao.DataAccessException;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.http.converter.HttpMessageNotReadableException;
import org.springframework.validation.BindException;
import org.springframework.validation.FieldError;
import org.springframework.web.bind.MethodArgumentNotValidException;
import org.springframework.web.bind.MissingServletRequestParameterException;
import org.springframework.web.bind.annotation.ControllerAdvice;
import org.springframework.web.bind.annotation.ExceptionHandler;

/**
 * 全局异常处理：区分未登录、业务异常、参数错误与系统错误，避免向前端泄露内部异常信息。
 */
@ControllerAdvice
@Slf4j
public class MvcControllerAdvice {

    @ExceptionHandler(AuthException.class)
    public ResponseEntity<Result<String>> handleAuthException(AuthException e) {
        log.warn("未登录访问: {}", e.getMessage());
        return ResponseEntity.status(HttpStatus.UNAUTHORIZED)
                .body(Result.fail(e.getMessage() == null || e.getMessage().isBlank() ? "未登录" : e.getMessage()));
    }

    @ExceptionHandler(ValidateException.class)
    public ResponseEntity<Result<String>> handleValidateException(ValidateException e) {
        log.warn("校验失败: {}", e.getMessage());
        return ResponseEntity.status(HttpStatus.UNAUTHORIZED).body(Result.fail("未登录"));
    }

    @ExceptionHandler(BusinessException.class)
    public ResponseEntity<Result<String>> handleBusinessException(BusinessException e) {
        log.warn("业务异常: {}", e.getMessage());
        return ResponseEntity.status(e.getStatus()).body(Result.fail(e.getMessage()));
    }

    @ExceptionHandler(MethodArgumentNotValidException.class)
    public ResponseEntity<Result<String>> handleMethodArgumentNotValid(MethodArgumentNotValidException e) {
        String message = firstFieldError(e.getBindingResult().getFieldError());
        return ResponseEntity.badRequest().body(Result.fail(message));
    }

    @ExceptionHandler(BindException.class)
    public ResponseEntity<Result<String>> handleBindException(BindException e) {
        String message = firstFieldError(e.getBindingResult().getFieldError());
        return ResponseEntity.badRequest().body(Result.fail(message));
    }

    @ExceptionHandler({IllegalArgumentException.class, MissingServletRequestParameterException.class,
            HttpMessageNotReadableException.class})
    public ResponseEntity<Result<String>> handleBadRequest(Exception e) {
        log.warn("请求参数错误: {}", e.getMessage());
        return ResponseEntity.badRequest().body(Result.fail("请求参数错误"));
    }

    @ExceptionHandler(DataAccessException.class)
    public ResponseEntity<Result<String>> handleDataAccessException(DataAccessException e) {
        log.error("数据库错误", e);
        return ResponseEntity.status(HttpStatus.INTERNAL_SERVER_ERROR).body(Result.fail("数据库错误"));
    }

    @ExceptionHandler(RuntimeException.class)
    public ResponseEntity<Result<String>> handleRuntimeException(RuntimeException e) {
        log.error("未捕捉错误", e);
        return ResponseEntity.status(HttpStatus.INTERNAL_SERVER_ERROR).body(Result.fail("服务器内部错误"));
    }

    private String firstFieldError(FieldError fieldError) {
        if (fieldError == null) {
            return "请求参数错误";
        }
        return fieldError.getDefaultMessage() == null ? "请求参数错误" : fieldError.getDefaultMessage();
    }
}
