package com.wateryes.sqllineage.application.lineage;

import com.wateryes.sqllineage.domain.lineage.model.AnalysisContext;
import com.wateryes.sqllineage.domain.lineage.model.LineageResult;
import com.wateryes.sqllineage.domain.lineage.model.LineageRule;
import com.wateryes.sqllineage.domain.lineage.model.ParsedASTNode;
import jakarta.annotation.PostConstruct;
import org.springframework.stereotype.Component;

import java.util.Comparator;
import java.util.List;

/**
 * 规则引擎 - 按优先级排序规则，逐个执行匹配的规则，合并结果
 */
@Component
public class RuleEngine {

    private final List<LineageRule> rules;

    public RuleEngine(List<LineageRule> rules) {
        // 使用可变列表，支持排序操作
        this.rules = new java.util.ArrayList<>(rules);
    }

    @PostConstruct
    public void sortRules() {
        rules.sort(Comparator.comparingInt(LineageRule::getPriority));
    }

    /**
     * 对解析后的 AST 执行血缘分析规则
     *
     * @param ast 解析后的 AST 节点
     * @param ctx 分析上下文
     * @return 合并后的血缘分析结果
     */
    public LineageResult execute(ParsedASTNode ast, AnalysisContext ctx) {
        LineageResult result = new LineageResult();
        for (LineageRule rule : rules) {
            if (rule.matches(ast, ctx)) {
                LineageResult partial = rule.apply(ast, ctx);
                result.merge(partial);
            }
        }
        return result;
    }
}
