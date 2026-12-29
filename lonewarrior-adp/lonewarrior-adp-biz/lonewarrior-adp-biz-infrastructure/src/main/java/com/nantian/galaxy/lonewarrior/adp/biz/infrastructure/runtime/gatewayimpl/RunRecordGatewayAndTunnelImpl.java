package com.nantian.galaxy.lonewarrior.adp.biz.infrastructure.runtime.gatewayimpl;

import com.nantian.galaxy.lonewarrior.adp.biz.app.runtime.executor.query.DashboardQueryTunnel;
import com.nantian.galaxy.lonewarrior.adp.biz.client.dto.common.AdpConstants;
import com.nantian.galaxy.lonewarrior.adp.biz.client.dto.data.RunRecordDTO;
import com.nantian.galaxy.lonewarrior.adp.biz.domain.runtime.gateway.RunRecordGateway;
import com.nantian.galaxy.lonewarrior.adp.biz.domain.runtime.model.RunRecordEntity;
import com.nantian.galaxy.lonewarrior.adp.biz.infrastructure.runtime.convertor.RunRecordConvertor;
import com.nantian.galaxy.lonewarrior.adp.biz.infrastructure.runtime.mapper.RunRecordQueryMapper;
import com.nantian.galaxy.lonewarrior.adp.biz.infrastructure.runtime.repository.RunRecordRepository;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Repository;

import java.util.List;

/**
 * 运行审计写网关与大盘 CQRS 查询通道实现。
 *
 * @author LoneWarrior
 * @date 2026/12/27
 */
@Repository
public class RunRecordGatewayAndTunnelImpl implements RunRecordGateway, DashboardQueryTunnel {

    private static final Logger logger = LoggerFactory.getLogger(RunRecordGatewayAndTunnelImpl.class);

    private final RunRecordRepository repository;
    private final RunRecordConvertor convertor;
    private final RunRecordQueryMapper queryMapper;

    public RunRecordGatewayAndTunnelImpl(RunRecordRepository repository,
                                         RunRecordConvertor convertor,
                                         RunRecordQueryMapper queryMapper) {
        this.repository = repository;
        this.convertor = convertor;
        this.queryMapper = queryMapper;
    }

    @Override
    public void saveRunRecord(RunRecordEntity record) {
        repository.save(convertor.toDO(record));
        logger.debug("已落库运行审计记录 runId={}, status={}", record.getRunId(), record.getStatus());
    }

    @Override
    public List<RunRecordDTO> listRunsBySpace(String spaceId) {
        return queryMapper.toDTOList(
                repository.findAllBySpaceIdIsAndDeletedIsOrderByCreatedAtDesc(spaceId, AdpConstants.NOT_DELETED));
    }
}
