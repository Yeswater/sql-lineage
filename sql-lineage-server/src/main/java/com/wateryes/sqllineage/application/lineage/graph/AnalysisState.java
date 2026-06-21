package com.wateryes.sqllineage.application.lineage.graph;

import com.wateryes.sqllineage.domain.lineage.model.SqlLineageResult;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.util.HashSet;
import java.util.Set;

/**
 * Spring AI Graph 共享状态——记录 SQL 分析流程中每个步骤的中间数据
 * <p>
 * 此对象在 StateGraph 的节点之间传递，每个节点从 state 读取输入，
 * 处理后更新 state 中的对应字段，供下游节点消费。
 *
 * @author wateryes
 */
@Data
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class AnalysisState {

    /** 所属任务 ID */
    private String taskId;

    /** 当前正在执行的流程节点数据库 ID（用于更新状态） */
    private Long flowNodeId;

    /** 流程节点名称（用于前端展示） */
    private String flowNodeName;

    /* ========== SQL 输入 ========== */

    /** 原始 SQL 文本 */
    private String sqlText;

    /** SQL 索引（批量中的第几条） */
    private int sqlIndex;

    /* ========== NormalizeSQL 阶段输出 ========== */

    /** 规范化后的 SQL */
    private String normalizedSql;

    /** 规范化 SQL 的 MD5 值 */
    private String sqlMd5;

    /* ========== CheckDuplicate 阶段输出 ========== */

    /** 是否为重复 SQL */
    private boolean isDuplicate;

    /* ========== ExtractTables 阶段输出 ========== */

    /** 从 SQL 中提取的表名集合 */
    @Builder.Default
    private Set<String> tableNames = new HashSet<>();

    /* ========== BuildContext 阶段输出 ========== */

    /** 构建的上下文提示词 */
    private String contextPrompt;

    /** 分析路由原因（AUTO 模式） */
    private String routeReason;

    /** SQL 复杂度分级 */
    private String complexityTier;

    /* ========== AiAnalyze 阶段输出 ========== */

    /** AI 原始响应内容 */
    private String aiResponse;

    /* ========== ParserAnalyze 阶段输出 ========== */

    /** 解析器血缘结果（不含持久化） */
    private SqlLineageResult parserResult;

    /* ========== ParseResponse 阶段输出 ========== */

    /** AI 解析后的血缘结果 */
    private SqlLineageResult aiResult;

    /** 是否拥有 schema 元数据（影响 PARSER_HIGH / PARSER_MEDIUM） */
    private boolean hasSchema;

    /* ========== FusionResult 阶段输出 ========== */

    /** 融合后的最终血缘分析结果 */
    private SqlLineageResult result;

    /* ========== PersistResult 阶段输出 ========== */

    /** 持久化后的分析记录 ID */
    private Long analysisId;

    /* ========== 错误处理 ========== */

    /** 错误信息（非空表示节点执行出错） */
    private String error;

    /** 错误类型 */
    private String errorType;

    /** 是否跳过（重复 SQL 或空 SQL） */
    private boolean skipped;

    /** 跳过原因 */
    private String skipReason;
}
