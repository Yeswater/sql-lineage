package com.wateryes.sqllineage.application.lineage.fusion;

import com.wateryes.sqllineage.domain.lineage.model.*;
import org.springframework.stereotype.Component;

import java.util.List;

/**
 * 血缘融合引擎入口
 * <p>
 * 协调表级融合、字段级融合、冲突检测与置信度评分，
 * 将传统解析器与 AI 分析结果合并为统一的 {@link FusionResult}。
 */
@Component
public class LineageFusionEngine {

    private final TableLineageFuser tableFuser;
    private final ColumnLineageFuser columnFuser;
    private final ConflictDetector conflictDetector;

    public LineageFusionEngine(TableLineageFuser tableFuser,
                               ColumnLineageFuser columnFuser,
                               ConflictDetector conflictDetector) {
        this.tableFuser = tableFuser;
        this.columnFuser = columnFuser;
        this.conflictDetector = conflictDetector;
    }

    /**
     * 融合 parser 和 AI 的血缘结果
     *
     * @param parserResult 传统解析器结果
     * @param aiResult     AI 解析结果（可为 null）
     * @param hasSchema    是否拥有 schema 元数据
     * @return 融合后的结果
     */
    public FusionResult fuse(SqlLineageResult parserResult, SqlLineageResult aiResult, boolean hasSchema) {
        // 1. 表级融合（源表 + 目标表）
        List<LineageTableNode> fusedSourceTables = tableFuser.fuse(
                parserResult != null ? parserResult.getSourceTables() : null,
                aiResult != null ? aiResult.getSourceTables() : null);

        List<LineageTableNode> fusedTargetTables = tableFuser.fuse(
                parserResult != null ? parserResult.getTargetTables() : null,
                aiResult != null ? aiResult.getTargetTables() : null);

        // 2. 字段级融合
        List<List<LineageRelation>> fusedColumns = columnFuser.fuse(
                parserResult != null ? parserResult.getRelations() : null,
                aiResult != null ? aiResult.getRelations() : null);

        // 3. 冲突检测
        List<String> conflicts = conflictDetector.detect(
                parserResult != null ? parserResult.getRelations() : null,
                aiResult != null ? aiResult.getRelations() : null);

        // 4. 置信度评分
        boolean parserOk = parserResult != null;
        boolean aiOk = aiResult != null;
        boolean noConflict = conflicts.isEmpty();

        ConfidenceLevel confidence = score(parserOk, aiOk, noConflict, hasSchema);

        // 5. 解析来源
        String parseSource = determineSource(parserOk, aiOk, noConflict);

        return FusionResult.builder()
                .sourceTables(fusedSourceTables)
                .targetTables(fusedTargetTables)
                .relations(fusedColumns.get(0))
                .confidence(confidence)
                .conflicts(conflicts)
                .parseSource(parseSource)
                .build();
    }

    /**
     * 根据各项条件计算总体置信度
     */
    private ConfidenceLevel score(boolean parserOk, boolean aiOk, boolean noConflict, boolean hasSchema) {
        if (parserOk && aiOk && noConflict) return ConfidenceLevel.HYBRID;
        if (parserOk && aiOk && !noConflict) return ConfidenceLevel.CONFLICT;
        if (parserOk && hasSchema) return ConfidenceLevel.PARSER_HIGH;
        if (parserOk && !hasSchema) return ConfidenceLevel.PARSER_MEDIUM;
        if (aiOk) return ConfidenceLevel.AI_MEDIUM;
        return ConfidenceLevel.AI_LOW;
    }

    /**
     * 判定最终解析来源
     */
    private String determineSource(boolean parserOk, boolean aiOk, boolean noConflict) {
        if (parserOk && aiOk && noConflict) return "hybrid";
        if (parserOk && !aiOk) return "parser";
        if (!parserOk && aiOk) return "ai";
        if (parserOk && aiOk && !noConflict) return "hybrid";
        return "unknown";
    }
}
