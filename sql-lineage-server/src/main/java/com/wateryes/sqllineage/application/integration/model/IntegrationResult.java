package com.wateryes.sqllineage.application.integration.model;

import com.wateryes.sqllineage.domain.excel.model.ExcelImportResult;
import com.wateryes.sqllineage.domain.lineage.model.SqlLineageResult;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

/**
 * 集成分析结果
 *
 * @author wateryes
 */
@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class IntegrationResult {

    /** Excel 解析结果 */
    private ExcelImportResult excelResult;

    /** 血缘分析结果 */
    private SqlLineageResult lineageResult;

    /** 批处理任务 ID（用于流程跟踪） */
    private String taskId;
}
