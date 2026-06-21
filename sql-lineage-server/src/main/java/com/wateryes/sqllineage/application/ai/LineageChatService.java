package com.wateryes.sqllineage.application.ai;

import com.fasterxml.jackson.core.type.TypeReference;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.wateryes.sqllineage.domain.ai.model.PromptKey;
import com.wateryes.sqllineage.infrastructure.persistence.entity.LineageAnalysisEntity;
import com.wateryes.sqllineage.infrastructure.persistence.entity.LineageRelationEntity;
import com.wateryes.sqllineage.infrastructure.persistence.entity.LineageTableNodeEntity;
import com.wateryes.sqllineage.infrastructure.persistence.mapper.LineageAnalysisMapper;
import com.wateryes.sqllineage.infrastructure.persistence.mapper.LineageRelationMapper;
import com.wateryes.sqllineage.infrastructure.persistence.mapper.LineageTableNodeMapper;
import com.wateryes.sqllineage.infrastructure.ai.AiApiCallHelper;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.ai.chat.client.ChatClient;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Service;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;

/**
 * 血缘分析智能对话服务（支持 Tool Calling）
 */
@Service
public class LineageChatService {

    private static final Logger log = LoggerFactory.getLogger(LineageChatService.class);

    @Autowired
    private ChatClient chatClient;

    @Autowired
    private AiApiCallHelper aiApiCallHelper;

    @Autowired
    private PromptRegistryService promptRegistryService;

    @Autowired
    private LineageChatToolService lineageChatToolService;

    @Autowired
    private LineageAnalysisMapper analysisMapper;

    @Autowired
    private LineageTableNodeMapper tableNodeMapper;

    @Autowired
    private LineageRelationMapper relationMapper;

    private final ObjectMapper objectMapper = new ObjectMapper();

    /**
     * 基于分析上下文进行智能对话（可调用平台 Tool）
     */
    public String chat(Long analysisId, String message, String history) {
        String context = buildContext(analysisId);
        String systemPrompt = promptRegistryService.getPrompt(PromptKey.LINEAGE_CHAT);

        String userContent = """
                分析上下文：
                %s
                
                用户问题：%s
                
                如需查询影响/溯源/表血缘，请调用可用工具后再用中文汇总回答。
                """.formatted(context != null ? context : "无特定分析上下文", message);

        return aiApiCallHelper.executeWithRetry(
                () -> chatClient.prompt()
                        .system(systemPrompt)
                        .tools(lineageChatToolService)
                        .user(userContent)
                        .call()
                        .content(),
                "LineageChatService.chat",
                userContent.length());
    }

    /**
     * 基于多个分析记录进行综合对话
     */
    public String chatWithMultipleAnalyses(List<Long> analysisIds, String message) {
        StringBuilder contextBuilder = new StringBuilder();
        for (Long id : analysisIds) {
            contextBuilder.append("\n--- 分析 ").append(id).append(" ---\n");
            contextBuilder.append(buildContext(id));
        }
        String systemPrompt = promptRegistryService.getPrompt(PromptKey.LINEAGE_CHAT);

        return aiApiCallHelper.executeWithRetry(
                () -> chatClient.prompt()
                        .system(systemPrompt)
                        .tools(lineageChatToolService)
                        .user("""
                                以下是多次分析的综合上下文：
                                %s
                                
                                用户问题：%s
                                """.formatted(contextBuilder, message))
                        .call()
                        .content(),
                "LineageChatService.chatWithMultipleAnalyses",
                contextBuilder.length() + message.length());
    }

    private String buildContext(Long analysisId) {
        if (analysisId == null) {
            return null;
        }

        LineageAnalysisEntity analysis = analysisMapper.selectById(analysisId);
        if (analysis == null) {
            return null;
        }

        List<LineageTableNodeEntity> nodes = tableNodeMapper.selectByAnalysisId(analysisId);
        List<LineageRelationEntity> relations = relationMapper.selectByAnalysisId(analysisId);

        StringBuilder sb = new StringBuilder();
        sb.append("SQL 语句：\n").append(analysis.getOriginalSql()).append("\n\n");
        sb.append("摘要：").append(analysis.getSummary()).append("\n\n");
        sb.append("涉及的表（").append(nodes.size()).append(" 张）：\n");
        for (LineageTableNodeEntity node : nodes) {
            sb.append("  - ").append(node.getTableName())
                    .append(" (").append(node.getNodeType()).append(")\n");
        }
        sb.append("\n字段级关系（").append(relations.size()).append(" 条）\n");
        return sb.toString();
    }
}
