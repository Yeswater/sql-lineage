package com.wateryes.sqllineage.application.lineage.graph.nodes;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.wateryes.sqllineage.application.lineage.AnalysisFlowNodeService;
import com.wateryes.sqllineage.application.lineage.LineagePersistenceSupport;
import com.wateryes.sqllineage.application.lineage.graph.AnalysisState;
import com.wateryes.sqllineage.application.lineage.graph.LineageStateGraph;
import com.wateryes.sqllineage.application.metadata.ContextMemoryService;
import com.wateryes.sqllineage.domain.lineage.model.LineageRelation;
import com.wateryes.sqllineage.domain.lineage.model.LineageTableNode;
import com.wateryes.sqllineage.domain.lineage.model.SqlLineageResult;
import com.wateryes.sqllineage.infrastructure.persistence.entity.LineageAnalysisEntity;
import com.wateryes.sqllineage.infrastructure.persistence.entity.LineageRelationEntity;
import com.wateryes.sqllineage.infrastructure.persistence.entity.LineageTableNodeEntity;
import com.wateryes.sqllineage.infrastructure.persistence.mapper.LineageAnalysisMapper;
import com.wateryes.sqllineage.infrastructure.persistence.mapper.LineageRelationMapper;
import com.wateryes.sqllineage.infrastructure.persistence.mapper.LineageTableNodeMapper;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Propagation;
import org.springframework.transaction.annotation.Transactional;

import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.Map;

/**
 * 节点 7：持久化分析结果
 * <p>
 * 将解析后的 SQL 血缘分析结果写入数据库：
 * - lineage_analysis（分析主记录）
 * - lineage_table_node（表节点）
 * - lineage_relation（字段关系）
 * - 同时记录上下文记忆（供后续分析参考）
 *
 * @author wateryes
 */
@Component
public class PersistResultNode extends AbstractGraphNode {

    private static final Logger log = LoggerFactory.getLogger(PersistResultNode.class);

    private final LineageAnalysisMapper analysisMapper;

    private final LineageTableNodeMapper tableNodeMapper;

    private final LineageRelationMapper relationMapper;

    private final ContextMemoryService contextMemoryService;

    private final ObjectMapper objectMapper = new ObjectMapper();

    @Autowired
    public PersistResultNode(AnalysisFlowNodeService flowNodeService,
                             LineageAnalysisMapper analysisMapper,
                             LineageTableNodeMapper tableNodeMapper,
                             LineageRelationMapper relationMapper,
                             ContextMemoryService contextMemoryService) {
        super("persist_result", "持久化结果", flowNodeService, 9);
        this.analysisMapper = analysisMapper;
        this.tableNodeMapper = tableNodeMapper;
        this.relationMapper = relationMapper;
        this.contextMemoryService = contextMemoryService;
    }

    @Override
    protected Map<String, Object> processNode(AnalysisState state) {
        Map<String, Object> updates = new HashMap<>();

        SqlLineageResult result = (SqlLineageResult) state.getResult();
        if (result == null) {
            updates.put("skipped", true);
            updates.put("skipReason", "分析结果为空，无需持久化");
            return updates;
        }

        Long analysisId = doPersist(
                result,
                state.getParserResult(),
                state.getAiResult(),
                state.getAiResponse(),
                state.getSqlMd5(),
                state.getTaskId());
        updates.put("analysisId", analysisId);
        if (analysisId != null) {
            String subTaskId = AnalysisFlowNodeService.buildSubTaskId(state.getTaskId(), state.getSqlIndex());
            flowNodeService.bindAnalysisToSubTask(subTaskId, analysisId);
        }

        return updates;
    }

    /**
     * 执行持久化（在新事务中避免回滚影响 Graph 状态）
     */
    @Transactional(propagation = Propagation.REQUIRES_NEW)
    protected Long doPersist(SqlLineageResult result,
                             SqlLineageResult parserResult,
                             SqlLineageResult aiResult,
                             String aiRawResponse,
                             String sqlMd5,
                             String batchTaskId) {
        String sqlText = result.getOriginalSql();
        if (sqlText == null || sqlText.isBlank()) {
            return null;
        }

        String md5 = sqlMd5 != null ? sqlMd5 :
                com.wateryes.sqllineage.infrastructure.util.SqlNormalizer.md5(sqlText);

        // 写入分析主记录
        LineageAnalysisEntity analysis = LineageAnalysisEntity.builder()
                .originalSql(sqlText)
                .summary(result.getSummary())
                .rawResponse(result.getRawResponse())
                .sqlType(result.getSqlType())
                .sqlMd5(md5)
                .taskId(batchTaskId)
                .confidence(result.getConfidence())
                .parseSource(result.getParseSource())
                .build();
        try {
            if (parserResult != null) {
                analysis.setParserRawJson(objectMapper.writeValueAsString(parserResult));
            }
            if (aiRawResponse != null && !aiRawResponse.isBlank()) {
                analysis.setAiRawResponse(aiRawResponse);
            } else if (aiResult != null) {
                analysis.setAiRawResponse(objectMapper.writeValueAsString(aiResult));
            }
        } catch (Exception e) {
            log.warn("写入 parser/AI 原始 JSON 失败: {}", e.getMessage());
        }
        analysisMapper.insert(analysis);
        Long analysisId = analysis.getId();

        // 批量保存源表节点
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

        // 批量保存目标表节点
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

        // 批量保存字段关系
        if (result.getRelations() != null) {
            for (LineageRelation relation : LineagePersistenceSupport.filterPersistable(result.getRelations())) {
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

        // 记录上下文记忆
        if (contextMemoryService != null) {
            try {
                contextMemoryService.recordAnalysisMemory(analysisId);
            } catch (Exception e) {
                log.warn("记录上下文记忆失败: {}", e.getMessage());
            }
        }

        return analysisId;
    }

    @Override
    protected String buildOutputSummary(Map<String, Object> result) {
        Map<String, Object> output = new LinkedHashMap<>();
        Long id = (Long) result.get("analysisId");
        output.put("analysisId", id != null ? id : "N/A");
        output.put("message", id != null ? "血缘结果已写入数据库" : "未持久化");
        return buildOutputLog(output);
    }
}
