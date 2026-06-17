package com.wateryes.sqllineage.interfaces.rest;

import com.wateryes.sqllineage.domain.shared.BizCode;
import com.wateryes.sqllineage.domain.shared.BusinessException;
import com.wateryes.sqllineage.domain.shared.Result;
import com.wateryes.sqllineage.application.integration.model.IntegrationRequest;
import com.wateryes.sqllineage.application.integration.model.IntegrationResult;
import com.wateryes.sqllineage.application.integration.DatabaseImportUseCase;
import com.wateryes.sqllineage.application.integration.ExcelSqlLineageUseCase;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.http.MediaType;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.multipart.MultipartFile;

/**
 * 全链路集成控制器（Excel → SQL → 血缘分析）
 *
 * @author wateryes
 */
@RestController
@RequestMapping("/api/v1/integration")
public class IntegrationController {

    @Autowired
    private ExcelSqlLineageUseCase excelSqlLineageUseCase;

    @Autowired
    private DatabaseImportUseCase databaseImportService;

    /**
     * Excel 上传 → SQL 生成 → 血缘分析
     */
    @PostMapping(value = "/excel-lineage", consumes = MediaType.MULTIPART_FORM_DATA_VALUE)
    public Result<IntegrationResult> excelToLineage(
            @RequestParam("file") MultipartFile file,
            @RequestParam(value = "tableName", required = false, defaultValue = "import_table") String tableName,
            @RequestParam(value = "sheetName", required = false) String sheetName,
            @RequestParam(value = "sheetIndex", required = false) Integer sheetIndex) {

        if (file.isEmpty()) {
            throw new BusinessException(BizCode.EXCEL_EMPTY);
        }

        IntegrationRequest request = IntegrationRequest.builder()
                .tableName(tableName)
                .sheetName(sheetName)
                .sheetIndex(sheetIndex)
                .build();

        IntegrationResult result = excelSqlLineageUseCase.processExcelFile(file, request);
        return Result.success(result);
    }

    /**
     * 纯 SQL 血缘分析
     */
    @PostMapping("/sql-lineage")
    public Result<IntegrationResult> sqlLineage(@RequestBody String sqlText) {
        if (sqlText == null || sqlText.isBlank()) {
            throw new BusinessException(BizCode.SQL_EMPTY);
        }
        IntegrationResult result = excelSqlLineageUseCase.processSqlText(sqlText);
        return Result.success(result);
    }

    /**
     * 批量导入——上传 Excel 文件，将已有血缘数据导入数据库
     */
    @PostMapping(value = "/import", consumes = MediaType.MULTIPART_FORM_DATA_VALUE)
    public Result<DatabaseImportUseCase.ImportResult> importDatabase(
            @RequestParam("file") MultipartFile file,
            @RequestParam(value = "sheetName", required = false, defaultValue = "financial_sql_test") String sheetName) {

        if (file.isEmpty()) {
            throw new BusinessException(BizCode.EXCEL_EMPTY);
        }

        try {
            DatabaseImportUseCase.ImportResult result = databaseImportService.importFromExcel(
                    file.getInputStream(), sheetName);
            return Result.success(result);
        } catch (java.io.IOException e) {
            throw new BusinessException(BizCode.EXCEL_PARSE_ERROR, "文件读取失败: " + e.getMessage());
        }
    }
}
