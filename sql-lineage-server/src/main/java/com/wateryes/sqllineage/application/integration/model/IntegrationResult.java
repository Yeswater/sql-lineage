package com.wateryes.sqllineage.application.integration.model;

import com.wateryes.sqllineage.domain.excel.model.ExcelImportResult;
import com.wateryes.sqllineage.domain.lineage.model.SqlLineageResult;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class IntegrationResult {

    private ExcelImportResult excelResult;

    private SqlLineageResult lineageResult;
}
