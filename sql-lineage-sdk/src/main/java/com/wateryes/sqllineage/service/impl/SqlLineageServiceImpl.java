package com.wateryes.sqllineage.service.impl;

import com.fasterxml.jackson.core.type.TypeReference;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.wateryes.sqllineage.entity.LineageAnalysis;
import com.wateryes.sqllineage.entity.LineageRelationEntity;
import com.wateryes.sqllineage.entity.LineageTableNodeEntity;
import com.wateryes.sqllineage.model.*;
import com.wateryes.sqllineage.repository.LineageAnalysisRepository;
import com.wateryes.sqllineage.repository.LineageRelationRepository;
import com.wateryes.sqllineage.repository.LineageTableNodeRepository;
import com.wateryes.sqllineage.service.SqlLineageService;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.ai.chat.client.ChatClient;
import org.springframework.ai.chat.messages.SystemMessage;
import org.springframework.ai.chat.messages.UserMessage;
import org.springframework.ai.chat.model.ChatModel;
import org.springframework.ai.chat.prompt.Prompt;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.Collections;
import java.util.List;
import java.util.Map;
import java.util.stream.Collectors;

@Service
public class SqlLineageServiceImpl implements SqlLineageService {

    private static final Logger log = LoggerFactory.getLogger(SqlLineageServiceImpl.class);

    @Autowired(required = false)
    private ChatModel chatModel;

    @Autowired(required = false)
    private ChatClient chatClient;

    @Autowired(required = false)
    private LineageAnalysisRepository analysisRepository;

    @Autowired(required = false)
    private LineageTableNodeRepository tableNodeRepository;

    @Autowired(required = false)
    private LineageRelationRepository relationRepository;

    private final ObjectMapper objectMapper = new ObjectMapper();

    private static final String SYSTEM_PROMPT = """
            你是一个专业的 SQL 血缘分析专家。请分析用户提供的 SQL 语句，输出结构化 JSON，
            字段说明：
            - summary: 血缘分析摘要
            - sourceTables: 源表列表，每个元素包含 tableName(表名), alias(别名), type(类型: table/view/cte/subquery), columns(涉及的列名列表)
            - targetTables: 目标表列表，结构与 sourceTables 一致
            - relations: 字段级关系列表，每个元素包含 sourceTable(源表), sourceColumn(源列), targetTable(目标表), targetColumn(目标列), relationType(关系类型: select/join/where/insert/update/delete/expression)

            只输出 JSON，不要包含任何其他文字。
            """;

    private static final String USER_PROMPT_TEMPLATE = """
            SQL 语句：
            ```
            %s
            ```
            请分析上述 SQL 的数据血缘关系。
            """;

    @Override
    public SqlLineageResult analyzeLineage(SqlLineageRequest request) {
        return doAnalyze(request.getSqlText());
    }

    @Override
    public SqlLineageResult analyzeLineage(String sqlText) {
        return doAnalyze(sqlText);
    }

    @Transactional
    protected SqlLineageResult doAnalyze(String sqlText) {
        SqlLineageResult.SqlLineageResultBuilder builder = SqlLineageResult.builder()
                .originalSql(sqlText);

        try {
            String responseContent = callAi(sqlText);
            builder.rawResponse(responseContent);

            Map<String, Object> parsed = objectMapper.readValue(responseContent,
                    new TypeReference<Map<String, Object>>() {});

            if (parsed.containsKey("summary")) {
                builder.summary(parsed.get("summary").toString());
            }
            if (parsed.containsKey("sourceTables")) {
                builder.sourceTables(objectMapper.convertValue(
                        parsed.get("sourceTables"),
                        new TypeReference<List<LineageTableNode>>() {}));
            }
            if (parsed.containsKey("targetTables")) {
                builder.targetTables(objectMapper.convertValue(
                        parsed.get("targetTables"),
                        new TypeReference<List<LineageTableNode>>() {}));
            }
            if (parsed.containsKey("relations")) {
                builder.relations(objectMapper.convertValue(
                        parsed.get("relations"),
                        new TypeReference<List<LineageRelation>>() {}));
            }
        } catch (Exception e) {
            log.error("SQL 血缘分析失败", e);
            builder.summary("分析失败: " + e.getMessage());
        }

        SqlLineageResult result = builder.build();
        persistResult(result);
        return result;
    }

    private void persistResult(SqlLineageResult result) {
        if (analysisRepository == null) {
            log.warn("LineageAnalysisRepository 未注入，跳过数据库持久化");
            return;
        }

        try {
            LineageAnalysis analysis = LineageAnalysis.builder()
                    .originalSql(result.getOriginalSql())
                    .summary(result.getSummary())
                    .rawResponse(result.getRawResponse())
                    .build();
            analysis = analysisRepository.save(analysis);
            Long analysisId = analysis.getId();

            if (result.getSourceTables() != null) {
                for (LineageTableNode node : result.getSourceTables()) {
                    LineageTableNodeEntity entity = LineageTableNodeEntity.builder()
                            .analysisId(analysisId)
                            .tableName(node.getTableName())
                            .alias(node.getAlias())
                            .nodeType("source")
                            .columns(node.getColumns() != null
                                    ? String.join(",", node.getColumns()) : null)
                            .build();
                    tableNodeRepository.save(entity);
                }
            }

            if (result.getTargetTables() != null) {
                for (LineageTableNode node : result.getTargetTables()) {
                    LineageTableNodeEntity entity = LineageTableNodeEntity.builder()
                            .analysisId(analysisId)
                            .tableName(node.getTableName())
                            .alias(node.getAlias())
                            .nodeType("target")
                            .columns(node.getColumns() != null
                                    ? String.join(",", node.getColumns()) : null)
                            .build();
                    tableNodeRepository.save(entity);
                }
            }

            if (result.getRelations() != null) {
                for (LineageRelation relation : result.getRelations()) {
                    LineageRelationEntity entity = LineageRelationEntity.builder()
                            .analysisId(analysisId)
                            .sourceTable(relation.getSourceTable())
                            .sourceColumn(relation.getSourceColumn())
                            .targetTable(relation.getTargetTable())
                            .targetColumn(relation.getTargetColumn())
                            .relationType(relation.getRelationType())
                            .build();
                    relationRepository.save(entity);
                }
            }

            log.info("血缘分析结果已持久化，analysisId={}", analysisId);
        } catch (Exception e) {
            log.error("持久化血缘分析结果失败", e);
        }
    }

    private String callAi(String sqlText) {
        String userPrompt = USER_PROMPT_TEMPLATE.formatted(sqlText);

        if (chatClient != null) {
            return chatClient.prompt()
                    .system(SYSTEM_PROMPT)
                    .user(userPrompt)
                    .call()
                    .content();
        }

        if (chatModel != null) {
            Prompt prompt = new Prompt(List.of(
                    new SystemMessage(SYSTEM_PROMPT),
                    new UserMessage(userPrompt)
            ));
            var response = chatModel.call(prompt);
            return response.getResult().getOutput().getContent();
        }

        throw new IllegalStateException("ChatModel 或 ChatClient 未配置，请检查 spring.ai 配置");
    }
}
