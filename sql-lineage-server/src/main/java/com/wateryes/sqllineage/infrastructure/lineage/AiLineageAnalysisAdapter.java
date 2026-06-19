package com.wateryes.sqllineage.infrastructure.lineage;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.fasterxml.jackson.core.type.TypeReference;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.wateryes.sqllineage.application.lineage.LineageConfidenceSupport;
import com.wateryes.sqllineage.application.lineage.port.LineageAnalysisPort;
import com.wateryes.sqllineage.application.metadata.ContextMemoryService;
import com.wateryes.sqllineage.application.metadata.MetadataUseCase;
import com.wateryes.sqllineage.domain.lineage.model.*;
import com.wateryes.sqllineage.domain.shared.BizCode;
import com.wateryes.sqllineage.domain.shared.BusinessException;
import org.springframework.web.client.RestClientException;
import com.wateryes.sqllineage.infrastructure.persistence.entity.LineageAnalysisEntity;
import com.wateryes.sqllineage.infrastructure.persistence.entity.LineageRelationEntity;
import com.wateryes.sqllineage.infrastructure.persistence.entity.LineageTableNodeEntity;
import com.wateryes.sqllineage.infrastructure.persistence.mapper.LineageAnalysisMapper;
import com.wateryes.sqllineage.infrastructure.persistence.mapper.LineageRelationMapper;
import com.wateryes.sqllineage.infrastructure.persistence.mapper.LineageTableNodeMapper;
import com.wateryes.sqllineage.infrastructure.util.SqlNormalizer;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.ai.chat.client.ChatClient;
import org.springframework.ai.chat.messages.SystemMessage;
import org.springframework.ai.chat.messages.UserMessage;
import org.springframework.ai.chat.model.ChatModel;
import org.springframework.ai.chat.prompt.Prompt;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Propagation;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDateTime;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.concurrent.ConcurrentHashMap;

/**
 * SQL 血缘分析服务实现
 * <p>
 * 职责：提取表名 → 注入基线上下文 → AI 调用 → 结果解析 → 持久化编排。
 * 包含 SQL 文本 MD5 缓存（减少重复 AI 调用）。不内置自动重试，超时或错误由页面手动重试。
 *
 * @author wateryes
 */
@Service
public class AiLineageAnalysisAdapter implements LineageAnalysisPort {

    private static final Logger log = LoggerFactory.getLogger(AiLineageAnalysisAdapter.class);

    /** 发送给 AI 的 SQL 文本最大长度（字符数），超出部分截断丢弃 */
    private static final int MAX_INPUT_SQL_LENGTH = 20000;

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
    private LineageAnalysisMapper analysisMapper;

    @Autowired
    private LineageTableNodeMapper tableNodeMapper;

    @Autowired
    private LineageRelationMapper relationMapper;

    @Autowired
    private MetadataUseCase metadataService;

    @Autowired(required = false)
    private ContextMemoryService contextMemoryService;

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

    protected SqlLineageResult doAnalyze(String sqlText) {
        return doAnalyze(sqlText, null);
    }

    protected SqlLineageResult doAnalyze(String sqlText, List<TableSchema> externalSchemas) {
        if (sqlText == null || sqlText.isBlank()) {
            throw new BusinessException(BizCode.SQL_EMPTY);
        }

        // 截断超长 SQL，防止 AI 调用时超出上下文窗口
        String truncatedSql = sqlText;
        boolean truncated = false;
        if (sqlText.length() > MAX_INPUT_SQL_LENGTH) {
            truncatedSql = sqlText.substring(0, MAX_INPUT_SQL_LENGTH)
                    + "\n\n-- [以下省略 " + (sqlText.length() - MAX_INPUT_SQL_LENGTH) + " 字符]";
            truncated = true;
            log.warn("SQL 文本过长 ({} 字符)，截断至 {} 字符后发送给 AI",
                    sqlText.length(), MAX_INPUT_SQL_LENGTH);
        }

        SqlLineageResult.SqlLineageResultBuilder builder = SqlLineageResult.builder()
                .originalSql(sqlText);  // 保留完整原始 SQL

        // 1. 尝试从缓存获取（用原始 SQL 的 MD5 做缓存键，确保缓存命中不受截断影响）
        String sqlMd5 = md5(sqlText);
        CacheEntry cached = responseCache.get(sqlMd5);
        if (cached != null && !cached.isExpired()) {
            log.info("命中血缘分析缓存: md5={}", sqlMd5);
            builder.rawResponse(cached.responseContent);
            parseAndPopulate(builder, cached.responseContent);
            SqlLineageResult result = builder.build();
            result.setSqlMd5(sqlMd5);
            LineageConfidenceSupport.applyToResult(result, ConfidenceLevel.AI_MEDIUM, "ai");
            attachAnalysisId(result, sqlMd5);
            return result;
        }

        // 2. 从原始完整 SQL 提取表名（不受截断影响）
        Set<String> tableNames = metadataService.extractTableNames(sqlText);
        String memoryContext = "";
        if (contextMemoryService != null) {
            memoryContext = contextMemoryService.getRelevantContext(sqlText, tableNames);
            if (memoryContext != null && !memoryContext.equals("{}") && !memoryContext.isBlank()) {
                log.debug("注入上下文记忆: {}", memoryContext);
            } else {
                memoryContext = "";
            }
        }

        // 3. 构建上下文（从完整表名列表查询）
        List<TableSchema> contextSchemas = metadataService.buildContextForTables(tableNames);
        if (externalSchemas != null && !externalSchemas.isEmpty()) {
            contextSchemas = externalSchemas;
        }
        String contextPrompt = metadataService.buildContextPrompt(contextSchemas);

        // 4. 用截断后的 SQL 调用 AI
        String responseContent = callAi(truncatedSql, contextPrompt);
        builder.rawResponse(responseContent);

        // 5. 写入缓存（使用原始 SQL 的 MD5）
        if (responseCache.size() >= CACHE_MAX_SIZE) {
            responseCache.clear();
        }
        responseCache.put(sqlMd5, new CacheEntry(responseContent));

        // 6. 解析 AI 响应
        parseAndPopulate(builder, responseContent);

        SqlLineageResult result = builder.build();

        // 7. 在摘要中标记截断
        if (truncated && result.getSummary() != null) {
            result.setSummary("[SQL 过长已截断] " + result.getSummary());
        }

        // 8. 解析并设置 sqlType
        try {
            Map<String, Object> parsed = objectMapper.readValue(responseContent,
                    new TypeReference<Map<String, Object>>() {});
            if (parsed.containsKey("sqlType")) {
                result.setSqlType(parsed.get("sqlType").toString());
            }
        } catch (Exception e) {
            log.debug("解析 sqlType 失败，忽略: {}", e.getMessage());
        }

        result.setSqlMd5(sqlMd5);
        LineageConfidenceSupport.applyToResult(result, ConfidenceLevel.AI_MEDIUM, "ai");
        attachAnalysisId(result, sqlMd5);
        return result;
    }

    /**
     * 持久化并关联分析记录 ID（重复 SQL 则复用已有记录）
     */
    private void attachAnalysisId(SqlLineageResult result, String sqlMd5) {
        Long analysisId = persistResult(result);
        if (analysisId == null) {
            analysisId = findAnalysisIdByMd5(sqlMd5);
        }
        result.setAnalysisId(analysisId);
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
     * 实际 AI 调用，注入基线上下文字符串
     * <p>
     * 捕获 {@link RestClientException} 等 Spring AI 底层异常，转换为 {@link BusinessException}，
     * 便于上层统一记录错误日志。
     */
    private String callAi(String sqlText, String contextPrompt) {
        try {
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
                return response.getResult().getOutput().getText();
            }

            throw new BusinessException(BizCode.SERVICE_UNAVAILABLE, "AI 模型未配置，请检查 spring.ai 配置");
        } catch (BusinessException e) {
            throw e;
        } catch (RestClientException e) {
            log.error("AI 服务响应异常（RestClient）: {}", e.getMessage(), e);
            throw new BusinessException(BizCode.AI_CALL_FAILED,
                    "AI 服务响应异常: " + e.getMessage());
        } catch (Exception e) {
            log.error("AI 调用异常: {}", e.getMessage(), e);
            throw new BusinessException(BizCode.AI_CALL_FAILED,
                    "AI 调用失败: " + e.getMessage());
        }
    }

    /**
     * 持久化分析结果——基于规范化 SQL 的 MD5 进行数据库层面去重
     */
    @Transactional(propagation = Propagation.REQUIRES_NEW)
    protected Long persistResult(SqlLineageResult result) {
        try {
            String sqlText = result.getOriginalSql();
            if (sqlText == null || sqlText.isBlank()) {
                return null;
            }

            // 通过 SqlNormalizer 计算规范化 MD5
            String sqlMd5 = SqlNormalizer.md5(sqlText);

            // 检查是否已存在相同 MD5 的记录（即相同 SQL 内容），若存在则跳过持久化
            if (existsByMd5(sqlMd5)) {
                log.info("SQL 已存在（基于规范化 MD5 去重），跳过持久化，md5={}", sqlMd5);
                return null;
            }

            LineageAnalysisEntity analysis = LineageAnalysisEntity.builder()
                    .originalSql(sqlText)
                    .summary(result.getSummary())
                    .rawResponse(result.getRawResponse())
                    .sqlType(result.getSqlType())
                    .sqlMd5(sqlMd5)
                    .confidence(result.getConfidence())
                    .parseSource(result.getParseSource())
                    .build();
            analysisMapper.insert(analysis);
            Long analysisId = analysis.getId();

            // 批量保存所有节点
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
                    tableNodeMapper.insert(entity);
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
                    tableNodeMapper.insert(entity);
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
                            .confidence(relation.getConfidence())
                            .parseSource(relation.getParseSource())
                            .build();
                    relationMapper.insert(entity);
                }
            }

            log.info("血缘分析结果已持久化，analysisId={}", analysisId);

            // 记录上下文记忆（OpenCode 兼容）
            if (contextMemoryService != null) {
                try {
                    contextMemoryService.recordAnalysisMemory(analysisId);
                } catch (Exception e) {
                    log.warn("记录上下文记忆失败: {}", e.getMessage());
                }
            }

            return analysisId;
        } catch (Exception e) {
            log.error("持久化血缘分析结果失败", e);
            return null;
        }
    }

    /**
     * 根据规范化 SQL 的 MD5 查询已存在的记录 ID
     *
     * @param sqlMd5 规范化 SQL 的 MD5
     * @return 存在返回记录 ID，否则返回 null
     */
    private boolean existsByMd5(String sqlMd5) {
        if (sqlMd5 == null || sqlMd5.isBlank()) {
            return false;
        }
        return analysisMapper.selectCount(
                new LambdaQueryWrapper<LineageAnalysisEntity>()
                        .eq(LineageAnalysisEntity::getSqlMd5, sqlMd5)
        ) > 0;
    }

    /**
     * 根据 SQL MD5 查询已存在的分析记录 ID
     *
     * @param sqlMd5 规范化 SQL MD5
     * @return 分析记录 ID，不存在返回 null
     */
    private Long findAnalysisIdByMd5(String sqlMd5) {
        if (sqlMd5 == null || sqlMd5.isBlank()) {
            return null;
        }
        LineageAnalysisEntity entity = analysisMapper.selectOne(
                new LambdaQueryWrapper<LineageAnalysisEntity>()
                        .eq(LineageAnalysisEntity::getSqlMd5, sqlMd5)
                        .orderByDesc(LineageAnalysisEntity::getId)
                        .last("LIMIT 1"));
        return entity != null ? entity.getId() : null;
    }

    /**
     * 计算规范化 SQL 的 MD5（用于内存缓存键）
     */
    private String md5(String text) {
        return SqlNormalizer.md5(text);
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
