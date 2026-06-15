package com.wateryes.integration.controller;

import com.wateryes.integration.model.IntegrationRequest;
import com.wateryes.integration.model.IntegrationResult;
import com.wateryes.integration.service.ExcelSqlLineageService;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.multipart.MultipartFile;

@RestController
@RequestMapping("/api/integration")
public class ExcelSqlLineageController {

    @Autowired
    private ExcelSqlLineageService excelSqlLineageService;

    @PostMapping(value = "/excel-lineage", consumes = MediaType.MULTIPART_FORM_DATA_VALUE)
    public ResponseEntity<IntegrationResult> excelToLineage(
            @RequestParam("file") MultipartFile file,
            @RequestParam(value = "tableName", required = false, defaultValue = "import_table") String tableName,
            @RequestParam(value = "sheetName", required = false) String sheetName,
            @RequestParam(value = "sheetIndex", required = false) Integer sheetIndex) {

        IntegrationRequest request = IntegrationRequest.builder()
                .tableName(tableName)
                .sheetName(sheetName)
                .sheetIndex(sheetIndex)
                .build();

        IntegrationResult result = excelSqlLineageService.processExcelFile(file, request);
        return ResponseEntity.ok(result);
    }

    @PostMapping("/sql-lineage")
    public ResponseEntity<IntegrationResult> sqlLineage(@RequestBody String sqlText) {
        IntegrationResult result = excelSqlLineageService.processSqlText(sqlText);
        return ResponseEntity.ok(result);
    }
}
