package com.nantian.galaxy.lonewarrior.adp.biz.domain.common;

import com.alibaba.cola.exception.BizException;

/**
 * 领域业务规则校验冲突或非法状态异常（继承 COLA BizException，不依赖任何底层框架）。
 *
 * @author LoneWarrior
 * @date 2026/12/25
 */
public class AdpDomainException extends BizException {

    private static final long serialVersionUID = 1L;

    public AdpDomainException(String errCode, String errMessage) {
        super(errCode, errMessage);
    }
}
