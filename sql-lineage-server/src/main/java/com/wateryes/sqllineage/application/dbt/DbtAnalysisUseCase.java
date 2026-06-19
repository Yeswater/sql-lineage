package com.wateryes.sqllineage.application.dbt;

import com.wateryes.sqllineage.application.lineage.port.LineageAnalysisPort;
import com.wateryes.sqllineage.domain.lineage.model.SqlLineageResult;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Service;

import java.util.*;

/**
 * dbt 项目血缘分析用例
 * <p>
 * 对 dbt 模型（包含 Jinja 模板语法）执行全流程：模板展开 → 血缘分析 → 结果汇总。
 * 支持 {{ ref() }}、{{ source() }}、{{ config() }} 等模板语法的展开。
 * </p>
 *
 * @author wateryes
 */
@Service
public class DbtAnalysisUseCase {

    private static final Logger log = LoggerFactory.getLogger(DbtAnalysisUseCase.class);

    private final DbtTemplateExpander templateExpander;
    private final LineageAnalysisPort lineageAnalysisPort;

    public DbtAnalysisUseCase(DbtTemplateExpander templateExpander,
                               LineageAnalysisPort lineageAnalysisPort) {
        this.templateExpander = templateExpander;
        this.lineageAnalysisPort = lineageAnalysisPort;
    }

    /**
     * 分析单个 dbt 模型的血缘关系
     *
     * @param modelName   dbt 模型名称
     * @param templateSql 包含 Jinja 模板的 SQL
     * @param modelMapping 模型名称到实际表名的映射
     * @return 血缘分析结果
     */
    public SqlLineageResult analyzeModel(String modelName, String templateSql,
                                          Map<String, String> modelMapping) {
        log.info("分析 dbt 模型: modelName={}, sqlLen={}", modelName, templateSql.length());

        // 1. 设置模型映射
        templateExpander.setModelTableMapping(modelMapping);

        // 2. 展开模板
        String expandedSql = templateExpander.expand(templateSql);
        log.debug("模板展开完成: modelName={}, expandedSql={}",
                modelName, expandedSql.substring(0, Math.min(200, expandedSql.length())));

        // 3. 执行血缘分分析
        SqlLineageResult result = lineageAnalysisPort.analyzeLineage(expandedSql);

        // 4. 在原始 SQL 中记录模型信息
        result.setOriginalSql(templateSql);

        return result;
    }

    /**
     * 批量分析多个 dbt 模型
     *
     * @param models 模型名 → SQL 映射
     * @param modelMapping 模型名称到实际表名映射
     * @return 模型名 → 分析结果映射
     */
    public Map<String, SqlLineageResult> batchAnalyze(
            Map<String, String> models, Map<String, String> modelMapping) {
        Map<String, SqlLineageResult> results = new LinkedHashMap<>();
        for (Map.Entry<String, String> entry : models.entrySet()) {
            try {
                SqlLineageResult result = analyzeModel(entry.getKey(), entry.getValue(), modelMapping);
                results.put(entry.getKey(), result);
            } catch (Exception e) {
                log.error("dbt 模型分析失败: modelName={}", entry.getKey(), e);
                results.put(entry.getKey(), null);
            }
        }
        return results;
    }
}
