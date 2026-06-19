package com.wateryes.sqllineage.application.ai;

import com.fasterxml.jackson.core.type.TypeReference;
import com.fasterxml.jackson.databind.ObjectMapper;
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

import java.util.*;
import java.util.stream.Collectors;

/**
 * 血缘分析智能对话服务
 * <p>
 * 为前端 AI 聊天悬浮框提供智能对话能力，基于当前分析上下文进行问答。
 * 支持的对话场景：
 * <ul>
 *   <li>查询某次分析的 SQL 内容和摘要</li>
 *   <li>解释表之间的血缘关系</li>
 *   <li>分析数据流向</li>
 *   <li>SQL 优化建议</li>
 *   <li>比较多次分析结果</li>
 * </ul>
 *
 * @author wateryes
 */
@Service
public class LineageChatService {

    private static final Logger log = LoggerFactory.getLogger(LineageChatService.class);

    private static final String SYSTEM_PROMPT = """
            你是一个专业的 SQL 血缘分析助手，正在帮助用户理解 SQL 数据血缘关系。
            你可以基于已分析的 SQL 结果回答以下类型的问题：
            
            1. SQL 解读：解释 SQL 语句的含义、做了什么操作
            2. 血缘关系：解释源表和目标表之间的数据流向
            3. 字段级血缘：解释具体字段的转换和映射关系
            4. 影响分析：如果修改某张表，会影响到哪些下游表
            5. 溯源分析：某张表的数据来源于哪些上游表
            6. SQL 优化：对当前 SQL 给出索引、写法等优化建议
            7. 数据建模建议：基于表结构关系给出建模建议
            
            请基于用户提供的分析上下文（SQL、表节点、字段关系）回答问题。
            如果用户问的是分析上下文之外的问题，礼貌地引导回主题。
            回答请简洁、专业，使用中文。
            """;

    @Autowired
    private ChatClient chatClient;

    @Autowired
    private AiApiCallHelper aiApiCallHelper;

    @Autowired
    private LineageAnalysisMapper analysisMapper;

    @Autowired
    private LineageTableNodeMapper tableNodeMapper;

    @Autowired
    private LineageRelationMapper relationMapper;

    private final ObjectMapper objectMapper = new ObjectMapper();

    /**
     * 基于分析上下文进行智能对话
     *
     * @param analysisId 分析记录 ID（用于提供上下文）
     * @param message    用户消息
     * @param history    历史消息（用于多轮对话，格式：[{"role":"user"/"assistant","content":"..."}])
     * @return AI 回复内容
     */
    public String chat(Long analysisId, String message, String history) {
        // 1. 构建上下文
        String context = buildContext(analysisId);

        // 2. 构建消息历史
        List<Map<String, String>> messages = new ArrayList<>();
        messages.add(Map.of("role", "system", "content", SYSTEM_PROMPT));

        if (context != null && !context.isEmpty()) {
            messages.add(Map.of("role", "system", "content",
                    "当前分析上下文（供参考）：\n" + context));
        }

        // 添加历史消息
        if (history != null && !history.isBlank()) {
            try {
                List<Map<String, String>> historyMessages = objectMapper.readValue(
                        history, new TypeReference<List<Map<String, String>>>() {});
                messages.addAll(historyMessages);
            } catch (Exception e) {
                log.debug("解析历史消息失败，忽略: {}", e.getMessage());
            }
        }

        // 添加当前用户消息
        messages.add(Map.of("role", "user", "content", message));

        // 3. 调用 AI（与导入 Graph 共享全局并发控制与限流重试）
        String userContent = """
                分析上下文：
                %s
                
                用户问题：%s
                """.formatted(context != null ? context : "无特定分析上下文", message);

        return aiApiCallHelper.executeWithRetry(
                () -> chatClient.prompt()
                        .system(SYSTEM_PROMPT)
                        .user(userContent)
                        .call()
                        .content(),
                "LineageChatService.chat",
                userContent.length());
    }

    /**
     * 基于多个分析记录进行综合对话（比较分析等）
     */
    public String chatWithMultipleAnalyses(List<Long> analysisIds, String message) {
        StringBuilder contextBuilder = new StringBuilder();
        for (Long id : analysisIds) {
            contextBuilder.append("\n--- 分析 ").append(id).append(" ---\n");
            contextBuilder.append(buildContext(id));
        }

        return aiApiCallHelper.executeWithRetry(
                () -> chatClient.prompt()
                        .system(SYSTEM_PROMPT)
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

    /**
     * 构建分析上下文字符串
     */
    private String buildContext(Long analysisId) {
        if (analysisId == null) return null;

        LineageAnalysisEntity analysis = analysisMapper.selectById(analysisId);
        if (analysis == null) return null;

        List<LineageTableNodeEntity> nodes = tableNodeMapper.selectByAnalysisId(analysisId);
        List<LineageRelationEntity> relations = relationMapper.selectByAnalysisId(analysisId);

        StringBuilder sb = new StringBuilder();
        sb.append("SQL 语句：\n").append(analysis.getOriginalSql()).append("\n\n");
        sb.append("摘要：").append(analysis.getSummary()).append("\n\n");

        // 表节点
        sb.append("涉及的表（").append(nodes.size()).append(" 张）：\n");
        for (LineageTableNodeEntity node : nodes) {
            sb.append("  - ").append(node.getTableName())
                    .append(" (").append(node.getNodeType()).append(")");
            if (node.getAlias() != null && !node.getAlias().isBlank()) {
                sb.append(" 别名：").append(node.getAlias());
            }
            if (node.getColumns() != null && !node.getColumns().isBlank()) {
                sb.append(" 列：").append(node.getColumns());
            }
            sb.append("\n");
        }

        // 字段关系
        sb.append("\n字段级关系（").append(relations.size()).append(" 条）：\n");
        for (LineageRelationEntity rel : relations) {
            sb.append("  ").append(rel.getSourceTable()).append(".")
                    .append(rel.getSourceColumn()).append(" → ")
                    .append(rel.getTargetTable()).append(".")
                    .append(rel.getTargetColumn())
                    .append(" (").append(rel.getRelationType()).append(")\n");
        }

        return sb.toString();
    }
}
