package org.example.zhiku.exception;

import lombok.extern.slf4j.Slf4j;
import org.example.zhiku.common.enums.ErrorCode;
import org.example.zhiku.common.exception.BusinessException;
import org.example.zhiku.result.Result;
import org.springframework.dao.DataAccessException;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.http.converter.HttpMessageNotReadableException;
import org.springframework.validation.BindException;
import org.springframework.validation.FieldError;
import org.springframework.web.bind.MethodArgumentNotValidException;
import org.springframework.web.bind.annotation.ExceptionHandler;
import org.springframework.web.bind.annotation.RestControllerAdvice;
import org.springframework.web.method.annotation.MethodArgumentTypeMismatchException;
import org.springframework.web.multipart.MaxUploadSizeExceededException;

@Slf4j
@RestControllerAdvice
public class GlobalExceptionHandler {

    @ExceptionHandler(BusinessException.class)
    public ResponseEntity<Result<?>> handleBusinessException(BusinessException e){
        log.warn("业务异常：code={}, message={}", e.getCode(), e.getMessage());
        HttpStatus status = (e.getCode() == ErrorCode.UNAUTHORIZED.getCode()
                || e.getCode() == ErrorCode.INVALID.getCode())
                ? HttpStatus.UNAUTHORIZED
                : HttpStatus.BAD_REQUEST;
        return ResponseEntity.status(status).body(Result.fail(e.getCode(), e.getMessage()));
    }

    @ExceptionHandler({MethodArgumentNotValidException.class, BindException.class})
    public ResponseEntity<Result<?>> handleValidException(Exception e){
        FieldError fieldError = null;
        if (e instanceof MethodArgumentNotValidException validException) {
            fieldError = validException.getBindingResult().getFieldError();
        } else if (e instanceof BindException bindException) {
            fieldError = bindException.getBindingResult().getFieldError();
        }
        String message = fieldError != null && fieldError.getDefaultMessage() != null
                ? fieldError.getDefaultMessage()
                : ErrorCode.PARAM_ERROR.getMessage();
        return ResponseEntity.badRequest().body(Result.fail(ErrorCode.PARAM_ERROR.getCode(), message));
    }

    @ExceptionHandler(MaxUploadSizeExceededException.class)
    public ResponseEntity<Result<?>> handleMaxUpload(MaxUploadSizeExceededException e) {
        return ResponseEntity.badRequest().body(Result.fail(
                ErrorCode.DOCUMENT_TOO_LARGE.getCode(), ErrorCode.DOCUMENT_TOO_LARGE.getMessage()));
    }

    @ExceptionHandler(DataAccessException.class)
    public ResponseEntity<Result<?>> handleDataAccessException(DataAccessException e){
        log.error("数据库异常", e);
        return ResponseEntity.internalServerError().body(Result.fail(
                ErrorCode.DATAACCESS_ERROR.getCode(), ErrorCode.DATAACCESS_ERROR.getMessage()));
    }

    @ExceptionHandler(HttpMessageNotReadableException.class)
    public ResponseEntity<Result<?>> handleJsonException(HttpMessageNotReadableException e) {
        log.warn("JSON 参数格式错误");
        // 原错误代码：JSON 参数异常返回 HTTP 500。
        // 为什么改：请求体格式错误属于客户端 400，而不是服务器内部错误。
        // 改完后：前端传错 JSON 时可以正确得到 400。
        return ResponseEntity.badRequest().body(Result.fail(
                ErrorCode.PARAM_ERROR.getCode(), ErrorCode.PARAM_ERROR.getMessage()));
    }

    @ExceptionHandler(MethodArgumentTypeMismatchException.class)
    public ResponseEntity<Result<?>> handleTypeMismatch(MethodArgumentTypeMismatchException e) {
        log.warn("Path/Request 参数类型错误");
        return ResponseEntity.badRequest().body(Result.fail(
                ErrorCode.PARAM_ERROR.getCode(), ErrorCode.PARAM_ERROR.getMessage()));
    }

    @ExceptionHandler(Exception.class)
    public ResponseEntity<Result<?>> handleException(Exception e){
        log.error("未知全局异常", e);
        return ResponseEntity.internalServerError().body(Result.fail(
                ErrorCode.ERROR.getCode(), ErrorCode.ERROR.getMessage()));
    }
}
