package com.wateryes.sqllineage.interfaces.rest;

import com.wateryes.sqllineage.application.lineage.impact.ImpactAnalysisUseCase;
import com.wateryes.sqllineage.domain.lineage.model.ImpactResult;
import com.wateryes.sqllineage.domain.shared.Result;
import org.springframework.web.bind.annotation.*;

/**
 * 影响分析控制器——查询某张表变更时，会影响到哪些下游表
 * <p>
 * 已废弃，由 {@link LineageBrowseController} 替代。
 * 前端适配新端点后移除。
 *
 * @author wateryes
 * @deprecated 使用 {@link LineageBrowseController#browse(String, String, int)} 替代，
 *     路径为 GET /api/v1/sqllineage/browse?direction=downstream
 */
@Deprecated
@RestController
@RequestMapping("/api/v1/impact")
public class ImpactController {

    private final ImpactAnalysisUseCase impactAnalysisUseCase;

    public ImpactController(ImpactAnalysisUseCase impactAnalysisUseCase) {
        this.impactAnalysisUseCase = impactAnalysisUseCase;
    }

    /**
     * 执行影响分析
     *
     * @param tableName 被分析的表名
     * @param depth     最大遍历深度（可选，默认为 5）
     * @return 影响分析结果
     */
    @GetMapping("/analyze")
    public Result<ImpactResult> analyze(
            @RequestParam("tableName") String tableName,
            @RequestParam(value = "depth", required = false) Integer depth) {
        ImpactResult result = impactAnalysisUseCase.analyze(tableName, depth);
        return Result.success(result);
    }
}
