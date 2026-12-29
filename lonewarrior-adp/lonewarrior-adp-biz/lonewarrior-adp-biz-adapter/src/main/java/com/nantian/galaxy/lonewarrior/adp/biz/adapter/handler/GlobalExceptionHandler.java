package com.nantian.galaxy.lonewarrior.adp.biz.adapter.handler;

import com.alibaba.cola.exception.BizException;
import com.nantian.galaxy.lonewarrior.adp.biz.client.dto.common.ErrorCodeEnum;
import com.nantian.galaxy.lonewarrior.adp.biz.client.dto.common.ErrorException;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.MethodArgumentNotValidException;
import org.springframework.web.bind.annotation.ExceptionHandler;
import org.springframework.web.bind.annotation.RestControllerAdvice;

import java.util.LinkedHashMap;
import java.util.Map;

/**
 * 全局异常协议转换处理器（严格遵循错误返回体 code/type/level/description/message 规范）。
 *
 * @author LoneWarrior
 * @date 2026/12/25
 */
@RestControllerAdvice
public class GlobalExceptionHandler {

    private static final Logger logger = LoggerFactory.getLogger(GlobalExceptionHandler.class);

    @ExceptionHandler(ErrorException.class)
    public ResponseEntity<Map<String, Object>> handleErrorException(ErrorException ex) {
        ErrorCodeEnum codeEnum = ex.getErrorCode() == null ? ErrorCodeEnum.SERVER_ERROR : ex.getErrorCode();
        logger.warn("业务或接口异常: code={}, msg={}", codeEnum.getCode(), ex.getMessage());
        return ResponseEntity.status(resolveHttpStatus(codeEnum))
                .body(buildErrorBody(codeEnum, ex.getMessage()));
    }

    @ExceptionHandler(BizException.class)
    public ResponseEntity<Map<String, Object>> handleBizException(BizException ex) {
        logger.warn("领域规则校验拒绝: errCode={}, msg={}", ex.getErrCode(), ex.getMessage());
        ErrorCodeEnum codeEnum = resolveErrorCode(ex.getErrCode());
        return ResponseEntity.status(resolveHttpStatus(codeEnum))
                .body(buildErrorBody(codeEnum, ex.getMessage()));
    }

    private ErrorCodeEnum resolveErrorCode(String rawCode) {
        if (rawCode == null) {
            return ErrorCodeEnum.VALIDATION_ERROR;
        }
        for (ErrorCodeEnum item : ErrorCodeEnum.values()) {
            if (item.getCode().equals(rawCode)) {
                return item;
            }
        }
        return ErrorCodeEnum.VALIDATION_ERROR;
    }

    private HttpStatus resolveHttpStatus(ErrorCodeEnum codeEnum) {
        if (codeEnum == ErrorCodeEnum.PERMISSION_ERROR) {
            return HttpStatus.UNAUTHORIZED;
        }
        if (codeEnum == ErrorCodeEnum.NO_RESULT) {
            return HttpStatus.NOT_FOUND;
        }
        return HttpStatus.BAD_REQUEST;
    }

    @ExceptionHandler(MethodArgumentNotValidException.class)
    public ResponseEntity<Map<String, Object>> handleValidationException(MethodArgumentNotValidException ex) {
        String detail = ex.getBindingResult().getFieldError() != null
                ? ex.getBindingResult().getFieldError().getDefaultMessage()
                : "请求参数校验不通过";
        logger.warn("HTTP入参校验失败: {}", detail);
        return ResponseEntity.status(HttpStatus.BAD_REQUEST)
                .body(buildErrorBody(ErrorCodeEnum.VALIDATION_ERROR, detail));
    }

    @ExceptionHandler(Exception.class)
    public ResponseEntity<Map<String, Object>> handleUnexpectedException(Exception ex) {
        logger.error("未预期的服务端异常", ex);
        return ResponseEntity.status(HttpStatus.INTERNAL_SERVER_ERROR)
                .body(buildErrorBody(ErrorCodeEnum.SERVER_ERROR, ex.getMessage()));
    }

    private Map<String, Object> buildErrorBody(ErrorCodeEnum codeEnum, String dynamicMessage) {
        Map<String, Object> body = new LinkedHashMap<>(8);
        body.put("code", codeEnum.getCode());
        body.put("type", codeEnum.getType());
        body.put("level", codeEnum.getLevel());
        body.put("description", codeEnum.getDescription());
        body.put("message", dynamicMessage);
        return body;
    }
}
