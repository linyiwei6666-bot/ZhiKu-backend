package org.example.zhiku.common.exception;

import lombok.AllArgsConstructor;
import lombok.Data;
import lombok.Getter;
import org.example.zhiku.common.enums.ErrorCode;

@Getter
@AllArgsConstructor
public class BusinessException extends RuntimeException {
    private final int code;
    private final String message;

    public BusinessException(ErrorCode errorCode){
        super(errorCode.getMessage());
        this.code = errorCode.getCode();
        this.message = errorCode.getMessage();

    }
}
