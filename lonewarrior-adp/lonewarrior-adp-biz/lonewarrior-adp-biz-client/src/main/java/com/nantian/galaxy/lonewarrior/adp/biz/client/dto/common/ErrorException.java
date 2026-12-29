package com.nantian.galaxy.lonewarrior.adp.biz.client.dto.common;

/**
 * Web 应用统一业务与协议异常。
 *
 * @author LoneWarrior
 * @date 2026/12/25
 */
public class ErrorException extends RuntimeException {

    private static final long serialVersionUID = 1L;

    private final ErrorCodeEnum errorCode;

    public ErrorException(ErrorCodeEnum errorCode, String message) {
        super(message);
        this.errorCode = errorCode;
    }

    public ErrorException(ErrorCodeEnum errorCode, String message, Throwable cause) {
        super(message, cause);
        this.errorCode = errorCode;
    }

    public ErrorCodeEnum getErrorCode() {
        return errorCode;
    }
}
