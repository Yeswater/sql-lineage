package com.wateryes.easyexcel.controller;

import com.wateryes.easyexcel.model.ExcelImportResult;
import com.wateryes.easyexcel.model.ExcelParseConfig;
import com.wateryes.easyexcel.model.SqlGenerateConfig;
import com.wateryes.easyexcel.service.ExcelParserService;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.multipart.MultipartFile;

import java.io.IOException;
import java.util.Map;

@RestController
@RequestMapping("/api/easyexcel")
public class ExcelSdkController {

    @Autowired
    private ExcelParserService excelParserService;

    @PostMapping("/parse")
    public ResponseEntity<ExcelImportResult> parseExcel(
            @RequestParam("file") MultipartFile file,
            @RequestParam(value = "sheetName", required = false) String sheetName,
            @RequestParam(value = "sheetIndex", required = false) Integer sheetIndex,
            @RequestParam(value = "tableName", required = false, defaultValue = "import_table") String tableName,
            @RequestParam(value = "hasHeader", required = false, defaultValue = "true") boolean hasHeader,
            @RequestBody(required = false) Map<String, String> columnMapping) {

        if (columnMapping == null) {
            columnMapping = Map.of();
        }

        ExcelParseConfig parseConfig = ExcelParseConfig.builder()
                .sheetName(sheetName)
                .sheetIndex(sheetIndex)
                .columnMapping(columnMapping)
                .hasHeader(hasHeader)
                .build();

        SqlGenerateConfig sqlConfig = SqlGenerateConfig.builder()
                .tableName(tableName)
                .build();

        try {
            ExcelImportResult result = excelParserService.parseAndGenerateSql(
                    file.getInputStream(), parseConfig, sqlConfig);
            return ResponseEntity.ok(result);
        } catch (IOException e) {
            return ResponseEntity.badRequest().build();
        }
    }
}
