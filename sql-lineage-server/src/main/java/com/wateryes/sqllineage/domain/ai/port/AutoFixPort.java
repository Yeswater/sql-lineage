package com.wateryes.sqllineage.domain.ai.port;

import com.wateryes.sqllineage.domain.ai.model.AutoFixProposal;

/**
 * AI 自动修复端口——定义 AI 诊断 CONFLICT 并生成修复方案的契约
 *
 * @author wateryes
 */
public interface AutoFixPort {

    /**
     * 让 AI 分析 CONFLICT 结果的根因并生成修复建议
     *
     * @param conflictAnalysisId CONFLICT 状态的分析记录 ID
     * @param originalSql        原始 SQL
     * @param parserResultJson   传统引擎的解析结果（JSON）
     * @param aiResultJson       AI 之前的分析结果（JSON）
     * @return AI 生成的修复建议
     */
    AutoFixProposal analyzeConflict(Long conflictAnalysisId, String originalSql,
                                     String parserResultJson, String aiResultJson);
}
