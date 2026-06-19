package com.wateryes.sqllineage.interfaces.rest;

import com.wateryes.sqllineage.application.lineage.trace.TraceAnalysisUseCase;
import com.wateryes.sqllineage.domain.lineage.model.TraceResult;
import com.wateryes.sqllineage.domain.shared.Result;
import org.springframework.web.bind.annotation.*;

/**
 * 溯源分析控制器——查询某张表的数据来源于哪些上游表
 *
 * @author wateryes
 */
@RestController
@RequestMapping("/api/v1/trace")
public class TraceController {

    private final TraceAnalysisUseCase traceAnalysisUseCase;

    public TraceController(TraceAnalysisUseCase traceAnalysisUseCase) {
        this.traceAnalysisUseCase = traceAnalysisUseCase;
    }

    /**
     * 执行溯源分析
     *
     * @param tableName 被分析的表名
     * @param depth     最大遍历深度（可选，默认为 5）
     * @return 溯源分析结果
     */
    @GetMapping("/analyze")
    public Result<TraceResult> analyze(
            @RequestParam("tableName") String tableName,
            @RequestParam(value = "depth", required = false) Integer depth) {
        TraceResult result = traceAnalysisUseCase.analyze(tableName, depth);
        return Result.success(result);
    }
}
