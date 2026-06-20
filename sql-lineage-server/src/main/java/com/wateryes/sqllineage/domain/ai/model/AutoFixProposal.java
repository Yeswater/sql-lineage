package com.wateryes.sqllineage.domain.ai.model;

import java.util.List;

/**
 * AI 自动修复建议——描述 AI 对 CONFLICT 状态分析结果的根因诊断和修复方案
 *
 * @author wateryes
 */
public class AutoFixProposal {

    /** CONFLICT 状态的分析记录 ID */
    private Long conflictAnalysisId;

    /** 原始 SQL 文本 */
    private String originalSql;

    /** AI 诊断的根因说明 */
    private String rootCause;

    /** 建议新增的字段级血缘关系 */
    private List<ProposedRelation> proposedRelations;

    /** 置信度（0-100） */
    private double confidence;

    /** 上游 HTTP 状态码（AI 调用失败时有值） */
    private Integer upstreamHttpStatus;

    /** 上游原始 error 响应体（AI 调用失败时有值） */
    private String upstreamErrorBody;

    /** AI 调用是否成功 */
    private boolean aiCallSuccess = true;

    public AutoFixProposal() {}

    public Long getConflictAnalysisId() { return conflictAnalysisId; }
    public void setConflictAnalysisId(Long conflictAnalysisId) { this.conflictAnalysisId = conflictAnalysisId; }
    public String getOriginalSql() { return originalSql; }
    public void setOriginalSql(String originalSql) { this.originalSql = originalSql; }
    public String getRootCause() { return rootCause; }
    public void setRootCause(String rootCause) { this.rootCause = rootCause; }
    public List<ProposedRelation> getProposedRelations() { return proposedRelations; }
    public void setProposedRelations(List<ProposedRelation> proposedRelations) { this.proposedRelations = proposedRelations; }
    public double getConfidence() { return confidence; }
    public void setConfidence(double confidence) { this.confidence = confidence; }
    public Integer getUpstreamHttpStatus() { return upstreamHttpStatus; }
    public void setUpstreamHttpStatus(Integer upstreamHttpStatus) { this.upstreamHttpStatus = upstreamHttpStatus; }
    public String getUpstreamErrorBody() { return upstreamErrorBody; }
    public void setUpstreamErrorBody(String upstreamErrorBody) { this.upstreamErrorBody = upstreamErrorBody; }
    public boolean isAiCallSuccess() { return aiCallSuccess; }
    public void setAiCallSuccess(boolean aiCallSuccess) { this.aiCallSuccess = aiCallSuccess; }

    /**
     * AI 建议新增的字段级关系
     */
    public static class ProposedRelation {
        private String sourceTable;
        private String sourceColumn;
        private String targetTable;
        private String targetColumn;
        private String relationType;

        public ProposedRelation() {}

        public ProposedRelation(String sourceTable, String sourceColumn,
                                 String targetTable, String targetColumn, String relationType) {
            this.sourceTable = sourceTable;
            this.sourceColumn = sourceColumn;
            this.targetTable = targetTable;
            this.targetColumn = targetColumn;
            this.relationType = relationType;
        }

        public String getSourceTable() { return sourceTable; }
        public void setSourceTable(String sourceTable) { this.sourceTable = sourceTable; }
        public String getSourceColumn() { return sourceColumn; }
        public void setSourceColumn(String sourceColumn) { this.sourceColumn = sourceColumn; }
        public String getTargetTable() { return targetTable; }
        public void setTargetTable(String targetTable) { this.targetTable = targetTable; }
        public String getTargetColumn() { return targetColumn; }
        public void setTargetColumn(String targetColumn) { this.targetColumn = targetColumn; }
        public String getRelationType() { return relationType; }
        public void setRelationType(String relationType) { this.relationType = relationType; }
    }
}
