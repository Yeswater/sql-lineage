package com.wateryes.integration.service.impl;

import com.wateryes.easyexcel.model.ExcelImportResult;
import com.wateryes.easyexcel.model.ExcelParseConfig;
import com.wateryes.easyexcel.model.SqlGenerateConfig;
import com.wateryes.easyexcel.service.ExcelParserService;
import com.wateryes.integration.model.IntegrationRequest;
import com.wateryes.integration.model.IntegrationResult;
import com.wateryes.integration.service.ExcelSqlLineageService;
import com.wateryes.sqllineage.model.SqlLineageResult;
import com.wateryes.sqllineage.service.SqlLineageService;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Service;
import org.springframework.web.multipart.MultipartFile;

import java.io.IOException;
import java.util.Map;

@Service
public class ExcelSqlLineageServiceImpl implements ExcelSqlLineageService {

    @Autowired
    private ExcelParserService excelParserService;

    @Autowired
    private SqlLineageService sqlLineageService;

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
