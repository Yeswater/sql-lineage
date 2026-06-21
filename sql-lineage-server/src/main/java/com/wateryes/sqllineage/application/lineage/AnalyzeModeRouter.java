package com.wateryes.sqllineage.application.lineage;

import com.wateryes.sqllineage.application.system.SystemConfigUseCase;
import com.wateryes.sqllineage.domain.lineage.SqlComplexityClassifier;
import com.wateryes.sqllineage.domain.lineage.model.AnalyzeMode;
import com.wateryes.sqllineage.domain.lineage.model.SqlComplexityTier;
import org.springframework.stereotype.Service;

/**
 * 分析模式路由——结合 system_config 与 SQL 复杂度规则决定 effective 模式
 */
@Service
public class AnalyzeModeRouter {

    private final SystemConfigUseCase systemConfigUseCase;

    public AnalyzeModeRouter(SystemConfigUseCase systemConfigUseCase) {
        this.systemConfigUseCase = systemConfigUseCase;
    }

    /**
     * 解析全局配置的分析模式
     */
    public AnalyzeMode configuredMode() {
        return AnalyzeMode.fromConfig(systemConfigUseCase.getValue("analyze_mode", AnalyzeMode.HYBRID.name()));
    }

    /**
     * 是否启用 AI 增强（system_config enable_ai_enhance）
     */
    public boolean aiEnhanceEnabled() {
        return "true".equalsIgnoreCase(systemConfigUseCase.getValue("enable_ai_enhance", "true"));
    }

    /**
     * 对单条 SQL 计算是否应调用 AI 节点
     *
     * @param sqlText SQL 文本
     * @return 路由决策
     */
    public RouteDecision resolve(String sqlText) {
        AnalyzeMode mode = configuredMode();
        SqlComplexityTier tier = SqlComplexityClassifier.classify(sqlText);
        String reason;

        if (!aiEnhanceEnabled()) {
            return new RouteDecision(false, AnalyzeMode.PARSER_ONLY, tier, "enable_ai_enhance=false，跳过 AI");
        }

        AnalyzeMode effective = mode;
        if (mode == AnalyzeMode.AUTO) {
            effective = tier == SqlComplexityTier.SIMPLE ? AnalyzeMode.PARSER_ONLY : AnalyzeMode.HYBRID;
            reason = SqlComplexityClassifier.explainReason(sqlText, tier);
        } else {
            reason = "全局 analyze_mode=" + mode.name();
        }

        boolean enableAi = switch (effective) {
            case PARSER_ONLY -> false;
            case AI_ONLY, HYBRID -> true;
            case AUTO -> tier != SqlComplexityTier.SIMPLE;
        };

        return new RouteDecision(enableAi, effective, tier, reason);
    }

    /**
     * 路由决策
     *
     * @param enableAi      是否进入 ai_analyze 节点
     * @param effectiveMode 有效分析模式
     * @param complexity    SQL 复杂度
     * @param reason        决策原因
     */
    public record RouteDecision(
            boolean enableAi,
            AnalyzeMode effectiveMode,
            SqlComplexityTier complexity,
            String reason) {
    }
}
