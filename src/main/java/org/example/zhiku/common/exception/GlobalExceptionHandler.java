package org.example.zhiku.common.exception;

import lombok.extern.slf4j.Slf4j;
import org.example.zhiku.common.enums.ErrorCode;
import org.example.zhiku.common.result.Result;
import org.springframework.dao.DataAccessException;
import org.springframework.http.ResponseEntity;
import org.springframework.http.converter.HttpMessageNotReadableException;
import org.springframework.web.bind.annotation.ExceptionHandler;
import org.springframework.web.bind.annotation.RestControllerAdvice;
import org.springframework.web.method.annotation.MethodArgumentTypeMismatchException;

@Slf4j
@RestControllerAdvice
public class GlobalExceptionHandler {

    @ExceptionHandler(BusinessException.class)
    public ResponseEntity<Result<?>> handleBusinessException(BusinessException e){
        log.warn("业务异常：code={}, message={}", e.getCode(), e.getMessage());
        return ResponseEntity.badRequest().body(Result.fail(e.getCode(), e.getMessage()));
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
