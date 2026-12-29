package com.nantian.galaxy.lonewarrior.adp.biz.infrastructure.runtime.convertor;

import com.nantian.galaxy.lonewarrior.adp.biz.domain.runtime.model.RunRecordEntity;
import com.nantian.galaxy.lonewarrior.adp.biz.infrastructure.runtime.dataobject.RunRecordDO;
import org.mapstruct.Mapper;
import org.mapstruct.ReportingPolicy;

/**
 * 运行审计 Entity -> DO 转换器。
 *
 * @author LoneWarrior
 * @date 2026/12/27
 */
@Mapper(componentModel = "spring", unmappedTargetPolicy = ReportingPolicy.IGNORE)
public interface RunRecordConvertor {

    /**
     * 领域实体转数据对象。
     *
     * @param entity 运行审计实体
     * @return 数据对象
     */
    RunRecordDO toDO(RunRecordEntity entity);
}
