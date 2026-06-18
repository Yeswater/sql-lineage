package com.wateryes.sqllineage.domain.lineage.model;

/**
 * 血缘规则 SPI - 每种 SQL 场景对应一个规则实现
 */
public interface LineageRule {

    /**
     * 是否匹配当前 AST
     *
     * @param ast 解析后的 AST 节点
     * @param ctx 分析上下文
     * @return true 表示该规则适用于当前 AST
     */
    boolean matches(ParsedASTNode ast, AnalysisContext ctx);

    /**
     * 执行规则，返回血缘结果
     *
     * @param ast 解析后的 AST 节点
     * @param ctx 分析上下文
     * @return 血缘分析结果
     */
    LineageResult apply(ParsedASTNode ast, AnalysisContext ctx);

    /**
     * 规则优先级（数字越小越优先）
     *
     * @return 优先级值
     */
    int getPriority();
}
