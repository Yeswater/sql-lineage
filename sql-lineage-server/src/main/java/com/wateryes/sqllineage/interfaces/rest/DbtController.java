package com.wateryes.sqllineage.interfaces.rest;

import com.wateryes.sqllineage.application.dbt.DbtAnalysisUseCase;
import com.wateryes.sqllineage.application.dbt.DbtTemplateExpander;
import com.wateryes.sqllineage.domain.lineage.model.SqlLineageResult;
import com.wateryes.sqllineage.domain.shared.Result;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.web.bind.annotation.*;

import java.util.*;

/**
 * dbt 项目血缘分析控制器
 * <p>
 * 支持 Jinja 模板展开与血缘分析：
 * <ul>
 *   <li>POST /api/v1/dbt/analyze — 分析单个 dbt 模型</li>
 *   <li>POST /api/v1/dbt/expand — 仅展开模板（预览）</li>
 *   <li>POST /api/v1/dbt/batch-analyze — 批量分析</li>
 * </ul>
 * </p>
 *
 * @author wateryes
 */
@RestController
@RequestMapping("/api/v1/dbt")
public class DbtController {

    private static final Logger log = LoggerFactory.getLogger(DbtController.class);

    private final DbtAnalysisUseCase dbtAnalysisUseCase;
    private final DbtTemplateExpander templateExpander;

    public DbtController(DbtAnalysisUseCase dbtAnalysisUseCase,
                          DbtTemplateExpander templateExpander) {
        this.dbtAnalysisUseCase = dbtAnalysisUseCase;
        this.templateExpander = templateExpander;
    }

    /**
     * 分析单个 dbt 模型的血缘关系
     *
     * @param request 包含模型名、模板 SQL 和模型映射的请求
     * @return 血缘分析结果
     */
    @PostMapping("/analyze")
    public Result<SqlLineageResult> analyze(@RequestBody DbtAnalyzeRequest request) {
        if (request.modelName == null || request.modelName.isBlank()) {
            return Result.badRequest("模型名称不能为空");
        }
        if (request.templateSql == null || request.templateSql.isBlank()) {
            return Result.badRequest("模板 SQL 不能为空");
        }

        Map<String, String> mapping = request.modelMapping != null ? request.modelMapping : Map.of();
        SqlLineageResult result = dbtAnalysisUseCase.analyzeModel(
                request.modelName, request.templateSql, mapping);
        return Result.success(result);
    }

    /**
     * 仅展开模板（预览用）
     */
    @PostMapping("/expand")
    public Result<Map<String, Object>> expand(@RequestBody DbtExpandRequest request) {
        if (request.templateSql == null || request.templateSql.isBlank()) {
            return Result.badRequest("模板 SQL 不能为空");
        }

        if (request.modelMapping != null) {
            templateExpander.setModelTableMapping(request.modelMapping);
        }

        String expanded = templateExpander.expand(request.templateSql);
        List<String> referencedModels = templateExpander.extractReferencedModels(request.templateSql);

        Map<String, Object> result = new LinkedHashMap<>();
        result.put("expandedSql", expanded);
        result.put("referencedModels", referencedModels);
        result.put("containsDbtSyntax", templateExpander.containsDbtSyntax(request.templateSql));

        return Result.success(result);
    }

    /**
     * 批量分析多个 dbt 模型
     */
    @PostMapping("/batch-analyze")
    public Result<Map<String, SqlLineageResult>> batchAnalyze(@RequestBody DbtBatchRequest request) {
        if (request.models == null || request.models.isEmpty()) {
            return Result.badRequest("模型列表不能为空");
        }

        Map<String, SqlLineageResult> results = dbtAnalysisUseCase.batchAnalyze(
                request.models, request.modelMapping != null ? request.modelMapping : Map.of());
        return Result.success(results);
    }

    // ========== 内部请求模型 ==========

    /** 单个模型分析请求 */
    public record DbtAnalyzeRequest(String modelName, String templateSql, Map<String, String> modelMapping) {}

    /** 模板展开请求 */
    public record DbtExpandRequest(String templateSql, Map<String, String> modelMapping) {}

    /** 批量分析请求 */
    public record DbtBatchRequest(Map<String, String> models, Map<String, String> modelMapping) {}
}
