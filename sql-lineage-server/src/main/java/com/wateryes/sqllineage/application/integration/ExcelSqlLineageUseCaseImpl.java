package com.wateryes.sqllineage.application.integration;

import com.wateryes.sqllineage.domain.excel.model.ExcelImportResult;
import com.wateryes.sqllineage.domain.excel.model.ExcelParseConfig;
import com.wateryes.sqllineage.domain.excel.model.SqlGenerateConfig;
import com.wateryes.sqllineage.application.excel.port.ExcelParserPort;
import com.wateryes.sqllineage.application.integration.model.IntegrationRequest;
import com.wateryes.sqllineage.application.integration.model.IntegrationResult;
import com.wateryes.sqllineage.application.integration.ExcelSqlLineageUseCase;
import com.wateryes.sqllineage.domain.lineage.model.SqlLineageResult;
import com.wateryes.sqllineage.application.lineage.port.LineageAnalysisPort;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Service;
import org.springframework.web.multipart.MultipartFile;

import java.io.IOException;
import java.util.Map;

@Service
public class ExcelSqlLineageUseCaseImpl implements ExcelSqlLineageUseCase {

    @Autowired
    private ExcelParserPort excelParserService;

    @Autowired
    private LineageAnalysisPort sqlLineageService;

    @Override
    public IntegrationResult processExcelFile(MultipartFile file, IntegrationRequest request) {
        Map<String, String> mapping = request.getColumnMapping();
        if (mapping == null) {
            mapping = Map.of();
        }

        ExcelParseConfig parseConfig = ExcelParseConfig.builder()
                .sheetName(request.getSheetName())
                .sheetIndex(request.getSheetIndex())
                .columnMapping(mapping)
                .hasHeader(true)
                .build();

        String tableName = request.getTableName() != null ? request.getTableName() : "import_table";
        SqlGenerateConfig sqlConfig = SqlGenerateConfig.builder()
                .tableName(tableName)
                .ignoreNull(false)
                .build();

        try {
            ExcelImportResult excelResult = excelParserService.parseAndGenerateSql(
                    file.getInputStream(), parseConfig, sqlConfig);

            SqlLineageResult lineageResult = null;
            if (excelResult.getSqlStatements() != null && !excelResult.getSqlStatements().isEmpty()) {
                StringBuilder combinedSql = new StringBuilder();
                for (String sql : excelResult.getSqlStatements()) {
                    combinedSql.append(sql).append("\n");
                }
                lineageResult = sqlLineageService.analyzeLineage(combinedSql.toString());
            }

            return IntegrationResult.builder()
                    .excelResult(excelResult)
                    .lineageResult(lineageResult)
                    .build();
        } catch (IOException e) {
            throw new RuntimeException("文件读取失败: " + e.getMessage(), e);
        }
    }

    @Override
    public IntegrationResult processSqlText(String sqlText) {
        SqlLineageResult lineageResult = sqlLineageService.analyzeLineage(sqlText);

        ExcelImportResult excelResult = ExcelImportResult.builder()
                .totalRows(0)
                .sqlStatements(java.util.List.of(sqlText))
                .build();

        return IntegrationResult.builder()
                .excelResult(excelResult)
                .lineageResult(lineageResult)
                .build();
    }
}
