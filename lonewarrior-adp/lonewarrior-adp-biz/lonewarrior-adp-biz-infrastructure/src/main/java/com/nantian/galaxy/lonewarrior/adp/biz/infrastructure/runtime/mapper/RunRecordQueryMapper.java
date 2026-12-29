package com.nantian.galaxy.lonewarrior.adp.biz.infrastructure.runtime.mapper;

import com.nantian.galaxy.lonewarrior.adp.biz.client.dto.data.RunRecordDTO;
import com.nantian.galaxy.lonewarrior.adp.biz.infrastructure.runtime.dataobject.RunRecordDO;
import org.mapstruct.Mapper;
import org.mapstruct.ReportingPolicy;

import java.util.List;

/**
 * 运行审计 CQRS DO -> DTO 映射器。
 *
 * @author LoneWarrior
 * @date 2026/12/27
 */
@Mapper(componentModel = "spring", unmappedTargetPolicy = ReportingPolicy.IGNORE)
public interface RunRecordQueryMapper {

    /**
     * 数据对象列表转 DTO 列表。
     *
     * @param list 审计DO列表
     * @return 审计DTO列表
     */
    List<RunRecordDTO> toDTOList(List<RunRecordDO> list);
}
