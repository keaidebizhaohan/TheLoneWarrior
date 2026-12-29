package com.nantian.galaxy.lonewarrior.adp.biz.client.dto.common;

/**
 * 系统预定义错误码枚举。
 *
 * @author LoneWarrior
 * @date 2026/12/25
 */
public enum ErrorCodeEnum {

    OK("OK", "CLIENT", "INFO", "一切OK"),
    PARAM_ERROR("PARAM_ERROR", "CLIENT", "WARN", "参数错误"),
    VALIDATION_ERROR("VALIDATION_ERROR", "CLIENT", "WARN", "校验错误"),
    PERMISSION_ERROR("PERMISSION_ERROR", "CLIENT", "WARN", "权限或API密钥鉴权失败"),
    STATUS_ERROR("STATUS_ERROR", "BUSINESS", "WARN", "状态错误"),
    NO_RESULT("NO_RESULT", "SERVER", "WARN", "没有查找到结果"),
    DATA_ERROR("DATA_ERROR", "BUSINESS", "WARN", "数据冲突或状态异常"),
    INTERFACE_ERROR("INTERFACE_ERROR", "SERVER", "FATAL", "底层AI引擎接口调用错误"),
    SERVER_ERROR("SERVER_ERROR", "SERVER", "FATAL", "服务端内部错误");

    private final String code;
    private final String type;
    private final String level;
    private final String description;

    ErrorCodeEnum(String code, String type, String level, String description) {
        this.code = code;
        this.type = type;
        this.level = level;
        this.description = description;
    }

    public String getCode() {
        return code;
    }

    public String getType() {
        return type;
    }

    public String getLevel() {
        return level;
    }

    public String getDescription() {
        return description;
    }
}
