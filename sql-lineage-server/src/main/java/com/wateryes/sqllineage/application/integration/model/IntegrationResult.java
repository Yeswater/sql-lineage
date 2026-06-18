package com.wateryes.sqllineage.application.integration.model;

import com.wateryes.sqllineage.domain.excel.model.ExcelImportResult;
import com.wateryes.sqllineage.domain.json.model.JsonImportResult;
import com.wateryes.sqllineage.domain.lineage.model.SqlLineageResult;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

/**
 * 集成分析结果
 * <p>
 * 支持 Excel 导入（excelResult）和 JSON 导入（jsonResult）两种模式的结果返回。
 *
 * @author wateryes
 */
@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class IntegrationResult {

    /** Excel 解析结果（Excel 导入模式） */
    private ExcelImportResult excelResult;

    /** JSON 解析结果（JSON 导入模式） */
    private JsonImportResult jsonResult;

    /** 血缘分析结果（同步模式） */
    private SqlLineageResult lineageResult;

    /** 批处理任务 ID（用于流程跟踪） */
    private String taskId;
}
