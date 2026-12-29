package com.nantian.galaxy.lonewarrior.adp.biz.domain.runtime.gateway;

import com.nantian.galaxy.lonewarrior.adp.biz.domain.runtime.model.RunRecordEntity;

/**
 * 运行遥测与审计记录持久化防腐层网关接口。
 *
 * @author LoneWarrior
 * @date 2026/12/27
 */
public interface RunRecordGateway {

    /**
     * 保存单次运行遥测审计记录。
     *
     * @param record 运行审计实体
     */
    void saveRunRecord(RunRecordEntity record);
}
