package com.wateryes.integration.model;

import com.wateryes.easyexcel.model.ExcelImportResult;
import com.wateryes.sqllineage.model.SqlLineageResult;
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
