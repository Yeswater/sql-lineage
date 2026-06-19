package com.wateryes.sqllineage.ai.domain.model;

import java.time.LocalDateTime;

/**
 * 实时血缘追踪事件——表示从 CDC 来源捕获的一条 SQL 及其血缘分析结果
 *
 * @author wateryes
 */
public class RealtimeLineageEvent {

    /** 事件唯一 ID */
    private String eventId;

    /** 来源标识（如 production-pg） */
    private String source;

    /** 捕获的 SQL */
    private String sqlText;

    /** SQL 方言 */
    private String dialect;

    /** SQL 被捕获的时间 */
    private LocalDateTime captureTime;

    /** SQL 被处理（分析完成）的时间 */
    private LocalDateTime processTime;

    /** 端到端延迟（毫秒） */
    private long latencyMs;

    /** 分析记录 ID（可为 null） */
    private Long analysisId;

    public RealtimeLineageEvent() {}

    public String getEventId() { return eventId; }
    public void setEventId(String eventId) { this.eventId = eventId; }
    public String getSource() { return source; }
    public void setSource(String source) { this.source = source; }
    public String getSqlText() { return sqlText; }
    public void setSqlText(String sqlText) { this.sqlText = sqlText; }
    public String getDialect() { return dialect; }
    public void setDialect(String dialect) { this.dialect = dialect; }
    public LocalDateTime getCaptureTime() { return captureTime; }
    public void setCaptureTime(LocalDateTime captureTime) { this.captureTime = captureTime; }
    public LocalDateTime getProcessTime() { return processTime; }
    public void setProcessTime(LocalDateTime processTime) { this.processTime = processTime; }
    public long getLatencyMs() { return latencyMs; }
    public void setLatencyMs(long latencyMs) { this.latencyMs = latencyMs; }
    public Long getAnalysisId() { return analysisId; }
    public void setAnalysisId(Long analysisId) { this.analysisId = analysisId; }
}
