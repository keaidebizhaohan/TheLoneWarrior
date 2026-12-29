package com.nantian.galaxy.lonewarrior.adp.biz.infrastructure.agent.gatewayimpl;

import com.nantian.galaxy.lonewarrior.adp.biz.app.agent.executor.query.AgentAppQueryTunnel;
import com.nantian.galaxy.lonewarrior.adp.biz.client.dto.common.AdpConstants;
import com.nantian.galaxy.lonewarrior.adp.biz.client.dto.common.PageResultDTO;
import com.nantian.galaxy.lonewarrior.adp.biz.client.dto.data.AgentAppDTO;
import com.nantian.galaxy.lonewarrior.adp.biz.client.dto.data.ChatSessionDTO;
import com.nantian.galaxy.lonewarrior.adp.biz.client.dto.query.ResourceListQry;
import com.nantian.galaxy.lonewarrior.adp.biz.domain.agent.gateway.AgentAppGateway;
import com.nantian.galaxy.lonewarrior.adp.biz.domain.agent.model.AgentAppEntity;
import com.nantian.galaxy.lonewarrior.adp.biz.domain.agent.model.ChatSessionEntity;
import com.nantian.galaxy.lonewarrior.adp.biz.infrastructure.agent.convertor.AgentAppConvertor;
import com.nantian.galaxy.lonewarrior.adp.biz.infrastructure.agent.dataobject.AgentAppDO;
import com.nantian.galaxy.lonewarrior.adp.biz.infrastructure.agent.dataobject.ChatSessionDO;
import com.nantian.galaxy.lonewarrior.adp.biz.infrastructure.agent.mapper.AgentAppQueryMapper;
import com.nantian.galaxy.lonewarrior.adp.biz.infrastructure.agent.repository.AgentAppRepository;
import com.nantian.galaxy.lonewarrior.adp.biz.infrastructure.agent.repository.ChatSessionRepository;
import org.apache.commons.collections4.CollectionUtils;
import org.apache.commons.lang3.StringUtils;
import org.springframework.stereotype.Repository;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;

/**
 * 智能体与会话领域网关及 CQRS 查询通道实现。
 *
 * @author LoneWarrior
 * @date 2026/12/25
 */
@Repository
public class AgentAppGatewayAndTunnelImpl implements AgentAppGateway, AgentAppQueryTunnel {

    private final AgentAppRepository agentRepository;
    private final ChatSessionRepository sessionRepository;
    private final AgentAppConvertor convertor;
    private final AgentAppQueryMapper queryMapper;

    public AgentAppGatewayAndTunnelImpl(AgentAppRepository agentRepository,
                                        ChatSessionRepository sessionRepository,
                                        AgentAppConvertor convertor,
                                        AgentAppQueryMapper queryMapper) {
        this.agentRepository = agentRepository;
        this.sessionRepository = sessionRepository;
        this.convertor = convertor;
        this.queryMapper = queryMapper;
    }

    @Override
    public AgentAppEntity saveAgent(AgentAppEntity entity) {
        AgentAppDO existing = agentRepository.findByAgentCodeIs(entity.getAgentCode());
        AgentAppDO toSave = convertor.toDO(entity);
        if (existing != null) {
            toSave.setId(existing.getId());
            toSave.setCreatedAt(existing.getCreatedAt());
        }
        toSave.setDeleted(AdpConstants.NOT_DELETED);
        return convertor.toEntity(agentRepository.save(toSave));
    }

    @Override
    public AgentAppEntity findAgentByCode(String agentCode) {
        AgentAppDO found = agentRepository.findByAgentCodeIsAndDeletedIs(agentCode, AdpConstants.NOT_DELETED);
        return found == null ? null : convertor.toEntity(found);
    }

    @Override
    public void deleteAgentByCode(String agentCode) {
        AgentAppDO found = agentRepository.findByAgentCodeIsAndDeletedIs(agentCode, AdpConstants.NOT_DELETED);
        if (found != null) {
            found.setDeleted(AdpConstants.DELETED);
            agentRepository.save(found);
        }
    }

    @Override
    public ChatSessionEntity saveChatSession(ChatSessionEntity sessionEntity) {
        ChatSessionDO toSave = convertor.toDO(sessionEntity);
        ChatSessionDO existing = sessionRepository.findBySessionCodeIsAndDeletedIs(
                sessionEntity.getSessionCode(), AdpConstants.NOT_DELETED);
        if (existing != null) {
            toSave.setId(existing.getId());
            toSave.setCreatedAt(existing.getCreatedAt());
        }
        toSave.setDeleted(AdpConstants.NOT_DELETED);
        return convertor.toEntity(sessionRepository.save(toSave));
    }

    @Override
    public ChatSessionEntity findChatSessionByCode(String sessionCode) {
        ChatSessionDO found = sessionRepository.findBySessionCodeIsAndDeletedIs(sessionCode, AdpConstants.NOT_DELETED);
        return found == null ? null : convertor.toEntity(found);
    }

    @Override
    public void deleteChatSessionByCode(String sessionCode) {
        ChatSessionDO found = sessionRepository.findBySessionCodeIsAndDeletedIs(sessionCode, AdpConstants.NOT_DELETED);
        if (found != null) {
            found.setDeleted(AdpConstants.DELETED);
            sessionRepository.save(found);
        }
    }

    @Override
    public AgentAppDTO getAgentByCode(String agentCode) {
        AgentAppDO found = agentRepository.findByAgentCodeIsAndDeletedIs(agentCode, AdpConstants.NOT_DELETED);
        return found == null ? null : queryMapper.toDTO(found);
    }

    @Override
    public List<AgentAppDTO> listAgentsByCodes(List<String> agentCodes) {
        if (CollectionUtils.isEmpty(agentCodes)) {
            return Collections.emptyList();
        }
        return queryMapper.toAgentDTOList(
                agentRepository.findAllByAgentCodeInAndDeletedIs(agentCodes, AdpConstants.NOT_DELETED));
    }

    @Override
    public PageResultDTO<AgentAppDTO> pageAgents(ResourceListQry qry) {
        String spaceId = (qry == null || StringUtils.isBlank(qry.getSpaceId()))
                ? AdpConstants.DEFAULT_SPACE_ID : qry.getSpaceId().trim();
        String keyword = (qry == null || qry.getKeyword() == null) ? "" : qry.getKeyword().trim().toLowerCase();
        int pageNum = (qry == null || qry.getPageNumber() == null || qry.getPageNumber() < 0)
                ? AdpConstants.DEFAULT_PAGE_NUMBER : qry.getPageNumber();
        int pageSize = (qry == null || qry.getPageSize() == null || qry.getPageSize() <= 0)
                ? AdpConstants.DEFAULT_PAGE_SIZE : qry.getPageSize();

        List<AgentAppDO> all = agentRepository.findAllBySpaceIdIsAndDeletedIsOrderByUpdatedAtDesc(
                spaceId, AdpConstants.NOT_DELETED);
        List<AgentAppDO> filtered = new ArrayList<>(all.size());
        for (AgentAppDO item : all) {
            if (keyword.isEmpty()
                    || item.getName().toLowerCase().contains(keyword)
                    || item.getAgentCode().toLowerCase().contains(keyword)) {
                filtered.add(item);
            }
        }

        int fromIndex = Math.min(pageNum * pageSize, filtered.size());
        int toIndex = Math.min(fromIndex + pageSize, filtered.size());
        List<AgentAppDTO> pageContent = queryMapper.toAgentDTOList(filtered.subList(fromIndex, toIndex));

        PageResultDTO<AgentAppDTO> pageResult = new PageResultDTO<>();
        pageResult.setPageNumber(pageNum);
        pageResult.setPageSize(pageSize);
        pageResult.setTotal((long) filtered.size());
        pageResult.setContent(pageContent);
        return pageResult;
    }

    @Override
    public List<ChatSessionDTO> listSessions(ResourceListQry qry) {
        String agentCode = qry == null ? "" : StringUtils.defaultString(qry.getGroupCode());
        String userId = (qry == null || StringUtils.isBlank(qry.getUserId()))
                ? AdpConstants.DEFAULT_USER_ID : qry.getUserId().trim();
        List<ChatSessionDTO> sessions = queryMapper.toSessionDTOList(
                sessionRepository.findAllByAgentCodeIsAndUserIdIsAndDeletedIsOrderByUpdatedAtDesc(
                        agentCode, userId, AdpConstants.NOT_DELETED));
        // 置顶会话优先展示，同组内保持更新时间倒序（List.sort 为稳定排序）
        List<ChatSessionDTO> sorted = new ArrayList<>(sessions);
        sorted.sort((a, b) -> Boolean.compare(Boolean.TRUE.equals(b.getPinned()), Boolean.TRUE.equals(a.getPinned())));
        return sorted;
    }
}
