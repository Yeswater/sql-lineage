package com.wateryes.sqllineage.infrastructure.lineage;

import com.fasterxml.jackson.core.type.TypeReference;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.wateryes.sqllineage.domain.shared.BizCode;
import com.wateryes.sqllineage.domain.shared.BusinessException;
import com.wateryes.sqllineage.infrastructure.persistence.entity.LineageAnalysisEntity;
import com.wateryes.sqllineage.infrastructure.persistence.entity.LineageRelationEntity;
import com.wateryes.sqllineage.infrastructure.persistence.entity.LineageTableNodeEntity;
import com.wateryes.sqllineage.domain.lineage.model.*;
import com.wateryes.sqllineage.infrastructure.persistence.repository.LineageAnalysisRepository;
import com.wateryes.sqllineage.infrastructure.persistence.repository.LineageRelationRepository;
import com.wateryes.sqllineage.infrastructure.persistence.repository.LineageTableNodeRepository;
import com.wateryes.sqllineage.application.metadata.MetadataUseCase;
import com.wateryes.sqllineage.application.lineage.port.LineageAnalysisPort;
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

import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.time.LocalDateTime;
import java.util.HexFormat;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.concurrent.ConcurrentHashMap;

/**
 * SQL 血缘分析服务实现
 * <p>
 * 职责：提取表名 → 注入基线上下文 → AI 调用 → 结果解析 → 持久化编排。
 * 包含 SQL 文本 MD5 缓存（减少重复 AI 调用）和重试逻辑。
 *
 * @author wateryes
 */
@Service
public class AiLineageAnalysisAdapter implements LineageAnalysisPort {

    private static final Logger log = LoggerFactory.getLogger(AiLineageAnalysisAdapter.class);

    /** 最大重试次数 */
    private static final int MAX_RETRIES = 2;

    /** 简单内存缓存：SQL MD5 → 原始 AI 响应文本 */
    private final Map<String, CacheEntry> responseCache = new ConcurrentHashMap<>();

    /** 缓存过期时间（分钟） */
    private static final long CACHE_TTL_MINUTES = 30;

    /** 缓存最大条目数 */
    private static final int CACHE_MAX_SIZE = 500;

    @Autowired
    private ChatModel chatModel;

    @Autowired
    private ChatClient chatClient;

    @Autowired
    private LineageAnalysisRepository analysisRepository;

    @Autowired
    private LineageTableNodeRepository tableNodeRepository;

    @Autowired
    private LineageRelationRepository relationRepository;

    @Autowired
    private MetadataUseCase metadataService;

    private final ObjectMapper objectMapper = new ObjectMapper();

    private static final String SYSTEM_PROMPT = """
            你是一个专业的 SQL 血缘分析专家。请分析用户提供的 SQL 语句，输出结构化 JSON，
            字段说明：
            - sqlType: SQL 类型，DDL/DML/DQL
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
            %s
            请分析上述 SQL 的数据血缘关系。
            """;

    @Override
    public SqlLineageResult analyzeLineage(SqlLineageRequest request) {
        return doAnalyze(request.getSqlText(), request.getTableSchemas());
    }

    @Override
    public SqlLineageResult analyzeLineage(String sqlText) {
        return doAnalyze(sqlText, null);
    }

    @Transactional
    protected SqlLineageResult doAnalyze(String sqlText) {
        return doAnalyze(sqlText, null);
    }

    @Transactional
    protected SqlLineageResult doAnalyze(String sqlText, List<TableSchema> externalSchemas) {
        SqlLineageResult.SqlLineageResultBuilder builder = SqlLineageResult.builder()
                .originalSql(sqlText);

        // 1. 尝试从缓存获取
        String sqlMd5 = md5(sqlText);
        CacheEntry cached = responseCache.get(sqlMd5);
        if (cached != null && !cached.isExpired()) {
            log.info("命中血缘分析缓存: md5={}", sqlMd5);
            builder.rawResponse(cached.responseContent);
            parseAndPopulate(builder, cached.responseContent);
            SqlLineageResult result = builder.build();
            persistResult(result);
            return result;
        }

        // 2. 构建上下文：提取 SQL 涉及的表名 → 查询基线元数据 + 历史分析结果
        Set<String> tableNames = metadataService.extractTableNames(sqlText);
        List<TableSchema> contextSchemas = metadataService.buildContextForTables(tableNames);

        // 如果请求中传入了外部表结构，合并进去
        if (externalSchemas != null && !externalSchemas.isEmpty()) {
            // 外部 schema 优先级更高
            contextSchemas = externalSchemas;
        }

        String contextPrompt = metadataService.buildContextPrompt(contextSchemas);

        // 3. 调用 AI（带重试），传入上下文
        String responseContent = callAiWithRetry(sqlText, contextPrompt);
        builder.rawResponse(responseContent);

        // 4. 写入缓存
        if (responseCache.size() >= CACHE_MAX_SIZE) {
            responseCache.clear();
        }
        responseCache.put(sqlMd5, new CacheEntry(responseContent));

        // 5. 解析 AI 响应
        parseAndPopulate(builder, responseContent);

        SqlLineageResult result = builder.build();

        // 6. 解析并设置 sqlType
        try {
            Map<String, Object> parsed = objectMapper.readValue(responseContent,
                    new TypeReference<Map<String, Object>>() {});
            if (parsed.containsKey("sqlType")) {
                result.setSqlType(parsed.get("sqlType").toString());
            }
        } catch (Exception e) {
            log.debug("解析 sqlType 失败，忽略: {}", e.getMessage());
        }

        persistResult(result);
        return result;
    }

    /**
     * 解析 AI 返回的 JSON 并填充结果
     */
    private void parseAndPopulate(SqlLineageResult.SqlLineageResultBuilder builder, String responseContent) {
        try {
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
            log.error("AI 响应 JSON 解析失败", e);
            builder.summary("AI 返回结果解析失败，请重试");
            throw new BusinessException(BizCode.AI_RESPONSE_PARSE_ERROR, "AI 返回结果解析失败: " + e.getMessage());
        }
    }

    /**
     * 调用 AI 并支持重试
     */
    private String callAiWithRetry(String sqlText, String contextPrompt) {
        Exception lastException = null;

        for (int attempt = 0; attempt <= MAX_RETRIES; attempt++) {
            try {
                if (attempt > 0) {
                    log.info("重试 AI 调用 (第 {}/{} 次)", attempt, MAX_RETRIES);
                    Thread.sleep(1000L * attempt);
                }
                return callAi(sqlText, contextPrompt);
            } catch (BusinessException e) {
                throw e;
            } catch (Exception e) {
                lastException = e;
                log.warn("AI 调用失败 (第 {} 次): {}", attempt + 1, e.getMessage());
            }
        }

        throw new BusinessException(BizCode.AI_CALL_FAILED,
                "AI 调用失败（已重试 " + MAX_RETRIES + " 次）: " +
                        (lastException != null ? lastException.getMessage() : "未知错误"));
    }

    /**
     * 实际 AI 调用，注入基线上下文字符串
     */
    private String callAi(String sqlText, String contextPrompt) {
        String userPrompt = USER_PROMPT_TEMPLATE.formatted(sqlText, contextPrompt);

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

        throw new BusinessException(BizCode.SERVICE_UNAVAILABLE, "AI 模型未配置，请检查 spring.ai 配置");
    }

    /**
     * 持久化分析结果（批量写入避免 N+1）
     */
    private void persistResult(SqlLineageResult result) {
        try {
            LineageAnalysisEntity analysis = LineageAnalysisEntity.builder()
                    .originalSql(result.getOriginalSql())
                    .summary(result.getSummary())
                    .rawResponse(result.getRawResponse())
                    .sqlType(result.getSqlType())
                    .build();
            analysis = analysisRepository.save(analysis);
            Long analysisId = analysis.getId();

            // 批量保存所有节点
            if (result.getSourceTables() != null) {
                List<LineageTableNodeEntity> sourceEntities = result.getSourceTables().stream()
                        .map(node -> LineageTableNodeEntity.builder()
                                .analysisId(analysisId)
                                .tableName(node.getTableName())
                                .alias(node.getAlias())
                                .nodeType("source")
                                .columns(node.getColumns() != null
                                        ? String.join(",", node.getColumns()) : null)
                                .build())
                        .toList();
                if (!sourceEntities.isEmpty()) {
                    tableNodeRepository.saveAll(sourceEntities);
                }
            }

            if (result.getTargetTables() != null) {
                List<LineageTableNodeEntity> targetEntities = result.getTargetTables().stream()
                        .map(node -> LineageTableNodeEntity.builder()
                                .analysisId(analysisId)
                                .tableName(node.getTableName())
                                .alias(node.getAlias())
                                .nodeType("target")
                                .columns(node.getColumns() != null
                                        ? String.join(",", node.getColumns()) : null)
                                .build())
                        .toList();
                if (!targetEntities.isEmpty()) {
                    tableNodeRepository.saveAll(targetEntities);
                }
            }

            if (result.getRelations() != null) {
                List<LineageRelationEntity> relationEntities = result.getRelations().stream()
                        .map(relation -> LineageRelationEntity.builder()
                                .analysisId(analysisId)
                                .sourceTable(relation.getSourceTable())
                                .sourceColumn(relation.getSourceColumn())
                                .targetTable(relation.getTargetTable())
                                .targetColumn(relation.getTargetColumn())
                                .relationType(relation.getRelationType())
                                .build())
                        .toList();
                if (!relationEntities.isEmpty()) {
                    relationRepository.saveAll(relationEntities);
                }
            }

            log.info("血缘分析结果已持久化，analysisId={}", analysisId);
        } catch (Exception e) {
            log.error("持久化血缘分析结果失败", e);
        }
    }

    /**
     * 计算 SQL 文本的 MD5（用于缓存键）
     */
    private String md5(String text) {
        try {
            MessageDigest md = MessageDigest.getInstance("MD5");
            byte[] digest = md.digest(text.getBytes(StandardCharsets.UTF_8));
            return HexFormat.of().formatHex(digest);
        } catch (NoSuchAlgorithmException e) {
            return String.valueOf(text.hashCode());
        }
    }

    /**
     * 内存缓存条目
     */
    private static class CacheEntry {
        private final String responseContent;
        private final LocalDateTime createdAt;

        CacheEntry(String responseContent) {
            this.responseContent = responseContent;
            this.createdAt = LocalDateTime.now();
        }

        boolean isExpired() {
            return createdAt.plusMinutes(CACHE_TTL_MINUTES).isBefore(LocalDateTime.now());
        }
    }
}
