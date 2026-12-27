package com.campus.bookmarket.common;

import lombok.Getter;

@Getter
public class BusinessException extends RuntimeException {

    private final int code;

    /** 消息模板参数，由 GlobalExceptionHandler 交给 MessageSource 格式化 */
    private final transient Object[] args;

    public BusinessException(String message, Object... args) {
        this(400, message, args);
    }

    public BusinessException(int code, String message, Object... args) {
        super(message);
        this.code = code;
        this.args = args == null ? new Object[0] : args;
    }
}
