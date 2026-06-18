package com.wateryes.sqllineage.domain.lineage.model;

/**
 * 置信度等级
 * <p>
 * 描述血缘分析结果的可靠程度，从高到低排列：
 * <ul>
 *   <li>HYBRID — 传统引擎 + AI 交叉验证一致，最高置信</li>
 *   <li>PARSER_HIGH — 传统引擎精确解析且有 schema，可审计</li>
 *   <li>PARSER_MEDIUM — 传统引擎解析但有歧义（如无 schema 的 SELECT *）</li>
 *   <li>AI_HIGH — AI 分析且多轮验证一致</li>
 *   <li>AI_MEDIUM — AI 单次分析</li>
 *   <li>AI_LOW — AI 分析但有不一致或不确定的警告</li>
 *   <li>CONFLICT — 传统引擎与 AI 结果冲突（需人工审核）</li>
 * </ul>
 */
public enum ConfidenceLevel {

    /** 传统引擎精确解析且有 schema，可审计 */
    PARSER_HIGH,
    /** 传统引擎解析但有歧义（如无 schema 的 SELECT *） */
    PARSER_MEDIUM,
    /** AI 分析且多轮验证一致 */
    AI_HIGH,
    /** AI 单次分析 */
    AI_MEDIUM,
    /** AI 分析但有不一致或不确定的警告 */
    AI_LOW,
    /** 传统引擎 + AI 交叉验证一致 */
    HYBRID,
    /** 传统引擎与 AI 结果冲突（需人工审核） */
    CONFLICT
}
