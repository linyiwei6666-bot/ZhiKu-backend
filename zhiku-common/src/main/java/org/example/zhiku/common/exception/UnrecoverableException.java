package org.example.zhiku.common.exception;

import org.example.zhiku.common.enums.ErrorCode;

/**
 * 不可恢复的业务错误。消费者应记录后正常确认（或转入死信），不要重新入队。
 */
public class UnrecoverableException extends BusinessException {
    public UnrecoverableException(ErrorCode errorCode) {
        super(errorCode);
    }
}
