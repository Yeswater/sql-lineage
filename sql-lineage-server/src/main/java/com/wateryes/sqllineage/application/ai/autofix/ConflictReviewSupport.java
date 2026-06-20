package com.wateryes.sqllineage.application.ai.autofix;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.wateryes.sqllineage.application.lineage.fusion.ConflictDetector;
import com.wateryes.sqllineage.domain.lineage.model.LineageRelation;
import com.wateryes.sqllineage.domain.lineage.model.SqlLineageResult;
import com.wateryes.sqllineage.infrastructure.persistence.entity.LineageAnalysisEntity;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Component;
import org.springframework.util.StringUtils;

import java.util.List;

/**
 * CONFLICT 审核辅助——从分析记录解析 parser/AI 结果并生成冲突明细
 */
@Component
public class ConflictReviewSupport {

    private static final Logger log = LoggerFactory.getLogger(ConflictReviewSupport.class);

    private final ObjectMapper objectMapper;

    private final ConflictDetector conflictDetector;

    public ConflictReviewSupport(ObjectMapper objectMapper, ConflictDetector conflictDetector) {
        this.objectMapper = objectMapper;
        this.conflictDetector = conflictDetector;
    }

    /**
     * 解析分析记录中的 parser / AI 原始 JSON，检测冲突条目
     *
     * @param analysis 分析主记录
     * @return 冲突明细（可为空列表）
     */
    public ConflictSnapshot buildSnapshot(LineageAnalysisEntity analysis) {
        SqlLineageResult parserResult = parseLineageJson(analysis.getParserRawJson());
        SqlLineageResult aiResult = parseLineageJson(analysis.getAiRawResponse());

        List<LineageRelation> parserRelations = parserResult != null ? parserResult.getRelations() : List.of();
        List<LineageRelation> aiRelations = aiResult != null ? aiResult.getRelations() : List.of();

        int parserCount = parserRelations != null ? parserRelations.size() : 0;
        int aiCount = aiRelations != null ? aiRelations.size() : 0;

        List<String> details = conflictDetector.detect(
                parserRelations != null ? parserRelations : List.of(),
                aiRelations != null ? aiRelations : List.of());

        return new ConflictSnapshot(
                details != null ? details : List.of(),
                parserCount,
                aiCount,
                parserResult,
                aiResult);
    }

    /**
     * 将 parser / AI JSON 解析为 {@link SqlLineageResult}
     *
     * @param json 原始 JSON 字符串
     * @return 解析结果，失败或为空时返回 null
     */
    public SqlLineageResult parseLineageJson(String json) {
        if (!StringUtils.hasText(json)) {
            return null;
        }
        try {
            return objectMapper.readValue(json.trim(), SqlLineageResult.class);
        } catch (Exception e) {
            log.debug("解析血缘 JSON 失败: {}", e.getMessage());
            return null;
        }
    }

    /**
     * 生成列表展示的冲突摘要（首条或统计）
     *
     * @param details 冲突明细
     * @return 摘要文本
     */
    public String buildConflictSummary(List<String> details) {
        if (details == null || details.isEmpty()) {
            return "暂无冲突明细（请重新分析以写入 parser/AI 原始 JSON）";
        }
        if (details.size() == 1) {
            return truncate(details.get(0), 120);
        }
        return details.size() + " 处冲突：" + truncate(details.get(0), 80);
    }

    private static String truncate(String text, int maxLen) {
        if (text == null) {
            return "";
        }
        return text.length() <= maxLen ? text : text.substring(0, maxLen) + "...";
    }

    /**
     * 冲突快照——供审核列表与人工诊断使用
     *
     * @param conflictDetails      人类可读冲突描述
     * @param parserRelationCount  解析器关系数
     * @param aiRelationCount      AI 关系数
     * @param parserResult         解析器完整结果（可为 null）
     * @param aiResult             AI 完整结果（可为 null）
     */
    public record ConflictSnapshot(
            List<String> conflictDetails,
            int parserRelationCount,
            int aiRelationCount,
            SqlLineageResult parserResult,
            SqlLineageResult aiResult) {

        public List<String> safeDetails() {
            return conflictDetails != null ? conflictDetails : List.of();
        }
    }
}
