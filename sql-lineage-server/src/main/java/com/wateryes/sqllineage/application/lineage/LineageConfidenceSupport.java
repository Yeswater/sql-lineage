package com.wateryes.sqllineage.application.lineage;

import com.wateryes.sqllineage.application.lineage.LineageConfidenceSupport;
import com.wateryes.sqllineage.domain.lineage.model.ConfidenceLevel;
import com.wateryes.sqllineage.domain.lineage.model.FusionResult;
import com.wateryes.sqllineage.domain.lineage.model.LineageRelation;
import com.wateryes.sqllineage.domain.lineage.model.SqlLineageResult;

import java.util.HashSet;
import java.util.List;
import java.util.Objects;
import java.util.Set;

/**
 * 血缘置信度标注工具——统一分析结果与关系级 confidence / parseSource 写入
 */
public final class LineageConfidenceSupport {

    private LineageConfidenceSupport() {
    }

    /**
     * 将 Sidecar 返回的置信度字符串映射为平台枚举名
     *
     * @param sidecarConfidence Sidecar 置信度（如 SQLGLOT_HIGH）
     * @return 平台置信度名称
     */
    public static String mapSidecarConfidence(String sidecarConfidence) {
        if (sidecarConfidence == null || sidecarConfidence.isBlank()) {
            return ConfidenceLevel.PARSER_MEDIUM.name();
        }
        return switch (sidecarConfidence.toUpperCase()) {
            case "SQLGLOT_HIGH" -> ConfidenceLevel.PARSER_HIGH.name();
            case "SQLGLOT_MEDIUM" -> ConfidenceLevel.PARSER_MEDIUM.name();
            default -> ConfidenceLevel.PARSER_MEDIUM.name();
        };
    }

    /**
     * 为分析结果及字段关系标注置信度与解析来源
     *
     * @param result       血缘分析结果
     * @param confidence   整体置信度
     * @param parseSource  解析来源（parser / ai / hybrid）
     */
    public static void applyToResult(SqlLineageResult result, ConfidenceLevel confidence, String parseSource) {
        if (result == null || confidence == null) {
            return;
        }
        String level = confidence.name();
        result.setConfidence(level);
        result.setParseSource(parseSource);
        applyToRelations(result.getRelations(), level, parseSource);
    }

    /**
     * 为关系列表标注置信度
     *
     * @param relations   字段关系列表
     * @param confidence  置信度名称
     * @param parseSource 解析来源
     */
    public static void applyToRelations(List<LineageRelation> relations, String confidence, String parseSource) {
        if (relations == null || confidence == null) {
            return;
        }
        for (LineageRelation relation : relations) {
            relation.setConfidence(confidence);
            relation.setParseSource(parseSource);
        }
    }

    /**
     * 为融合后的关系列表标注关系级置信度
     *
     * @param relations     融合后的关系列表
     * @param parserResult    解析器结果
     * @param aiResult        AI 结果
     * @param fusion          融合输出
     * @param hasSchema       是否拥有 schema
     */
    public static void annotateFusionRelations(List<LineageRelation> relations,
                                               SqlLineageResult parserResult,
                                               SqlLineageResult aiResult,
                                               FusionResult fusion,
                                               boolean hasSchema) {
        if (relations == null || fusion == null) {
            return;
        }
        Set<String> parserKeys = relationKeys(parserResult != null ? parserResult.getRelations() : null);
        Set<String> aiKeys = relationKeys(aiResult != null ? aiResult.getRelations() : null);
        String parseSource = fusion.getParseSource();
        ConfidenceLevel overall = fusion.getConfidence();

        for (LineageRelation relation : relations) {
            String key = relationKey(relation);
            boolean inParser = parserKeys.contains(key);
            boolean inAi = aiKeys.contains(key);

            ConfidenceLevel level;
            if (overall == ConfidenceLevel.CONFLICT) {
                if (inParser && inAi && mappingConflict(parserResult, aiResult, key)) {
                    level = ConfidenceLevel.CONFLICT;
                } else if (inAi && !inParser) {
                    level = ConfidenceLevel.AI_MEDIUM;
                } else if (inParser) {
                    level = hasSchema ? ConfidenceLevel.PARSER_HIGH : ConfidenceLevel.PARSER_MEDIUM;
                } else {
                    level = ConfidenceLevel.AI_MEDIUM;
                }
            } else if (overall == ConfidenceLevel.HYBRID) {
                if (inParser && inAi) {
                    level = ConfidenceLevel.HYBRID;
                } else if (inAi) {
                    level = ConfidenceLevel.AI_MEDIUM;
                } else {
                    level = hasSchema ? ConfidenceLevel.PARSER_HIGH : ConfidenceLevel.PARSER_MEDIUM;
                }
            } else if (overall == ConfidenceLevel.AI_MEDIUM || overall == ConfidenceLevel.AI_LOW) {
                level = overall;
            } else if (inParser) {
                level = hasSchema ? ConfidenceLevel.PARSER_HIGH : ConfidenceLevel.PARSER_MEDIUM;
            } else {
                level = ConfidenceLevel.AI_MEDIUM;
            }

            relation.setConfidence(level.name());
            relation.setParseSource(parseSource);
        }
    }

    private static Set<String> relationKeys(List<LineageRelation> relations) {
        Set<String> keys = new HashSet<>();
        if (relations == null) {
            return keys;
        }
        for (LineageRelation relation : relations) {
            keys.add(relationKey(relation));
        }
        return keys;
    }

    private static String relationKey(LineageRelation relation) {
        return (relation.getSourceTable() != null ? relation.getSourceTable() : "") + "."
                + (relation.getSourceColumn() != null ? relation.getSourceColumn() : "") + "→"
                + (relation.getTargetTable() != null ? relation.getTargetTable() : "") + "."
                + (relation.getTargetColumn() != null ? relation.getTargetColumn() : "");
    }

    private static boolean mappingConflict(SqlLineageResult parserResult,
                                           SqlLineageResult aiResult,
                                           String key) {
        LineageRelation parserRel = findByKey(parserResult != null ? parserResult.getRelations() : null, key);
        LineageRelation aiRel = findByKey(aiResult != null ? aiResult.getRelations() : null, key);
        if (parserRel == null || aiRel == null) {
            return false;
        }
        return !Objects.equals(parserRel.getSourceTable(), aiRel.getSourceTable())
                || !Objects.equals(parserRel.getSourceColumn(), aiRel.getSourceColumn())
                || !Objects.equals(parserRel.getTargetTable(), aiRel.getTargetTable())
                || !Objects.equals(parserRel.getTargetColumn(), aiRel.getTargetColumn());
    }

    private static LineageRelation findByKey(List<LineageRelation> relations, String key) {
        if (relations == null) {
            return null;
        }
        for (LineageRelation relation : relations) {
            if (key.equals(relationKey(relation))) {
                return relation;
            }
        }
        return null;
    }
}
