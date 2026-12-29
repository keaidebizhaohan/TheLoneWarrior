package com.nantian.galaxy.lonewarrior.adp.biz.app.resource.executor.query;

import com.alibaba.cola.dto.MultiResponse;
import com.nantian.galaxy.lonewarrior.adp.biz.client.dto.data.KnowledgeDocDTO;
import com.nantian.galaxy.lonewarrior.adp.biz.client.dto.data.LlmModelDTO;
import com.nantian.galaxy.lonewarrior.adp.biz.client.dto.data.SkillPackageDTO;
import com.nantian.galaxy.lonewarrior.adp.biz.client.dto.data.SpaceDTO;
import com.nantian.galaxy.lonewarrior.adp.biz.client.dto.data.ToolPluginDTO;
import com.nantian.galaxy.lonewarrior.adp.biz.client.dto.query.ResourceListQry;
import org.springframework.stereotype.Component;

/**
 * 平台资源中心 CQRS 读操作执行器。
 *
 * @author LoneWarrior
 * @date 2026/12/25
 */
@Component
public class PlatformResourceListQryExe {

    private final PlatformResourceQueryTunnel queryTunnel;

    public PlatformResourceListQryExe(PlatformResourceQueryTunnel queryTunnel) {
        this.queryTunnel = queryTunnel;
    }

    public MultiResponse<SpaceDTO> listSpaces(ResourceListQry qry) {
        return MultiResponse.of(queryTunnel.listSpaces(qry));
    }

    public MultiResponse<LlmModelDTO> listLlmModels(ResourceListQry qry) {
        return MultiResponse.of(queryTunnel.listLlmModels(qry));
    }

    public MultiResponse<ToolPluginDTO> listToolPlugins(ResourceListQry qry) {
        return MultiResponse.of(queryTunnel.listToolPlugins(qry));
    }

    public MultiResponse<SkillPackageDTO> listSkillPackages(ResourceListQry qry) {
        return MultiResponse.of(queryTunnel.listSkillPackages(qry));
    }

    public MultiResponse<KnowledgeDocDTO> listKnowledgeDocs(ResourceListQry qry) {
        return MultiResponse.of(queryTunnel.listKnowledgeDocs(qry));
    }
}
