package com.wateryes.sqllineage.interfaces.rest;

import com.wateryes.sqllineage.domain.shared.BizCode;
import com.wateryes.sqllineage.domain.shared.BusinessException;
import com.wateryes.sqllineage.domain.shared.Result;
import com.wateryes.sqllineage.domain.excel.model.ExcelImportResult;
import com.wateryes.sqllineage.domain.excel.model.ExcelParseConfig;
import com.wateryes.sqllineage.domain.excel.model.SqlGenerateConfig;
import com.wateryes.sqllineage.application.excel.port.ExcelParserPort;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.multipart.MultipartFile;

import java.io.IOException;
import java.util.Arrays;
import java.util.Map;

/**
 * Excel 解析与 SQL 生成控制器
 *
 * @author wateryes
 */
@RestController
@RequestMapping("/api/v1/easyexcel")
public class ExcelController {

    private static final Logger log = LoggerFactory.getLogger(ExcelController.class);

    /** 允许的 Excel 文件后缀 */
    private static final String[] ALLOWED_EXTENSIONS = {".xlsx", ".xls"};

    /** 魔数：xlsx/xls 文件头 */
    private static final byte[] XLSX_MAGIC = {0x50, 0x4B, 0x03, 0x04}; // PK\x03\x04
    private static final byte[] XLS_MAGIC = {(byte) 0xD0, (byte) 0xCF, (byte) 0x11, (byte) 0xE0}; // DOC\xE0

    @Autowired
    private ExcelParserPort excelParserService;

    /**
     * 解析 Excel 并生成 SQL
     */
    @PostMapping("/parse")
    public Result<ExcelImportResult> parseExcel(
            @RequestParam("file") MultipartFile file,
            @RequestParam(value = "sheetName", required = false) String sheetName,
            @RequestParam(value = "sheetIndex", required = false) Integer sheetIndex,
            @RequestParam(value = "tableName", required = false, defaultValue = "import_table") String tableName,
            @RequestParam(value = "hasHeader", required = false, defaultValue = "true") boolean hasHeader,
            @RequestBody(required = false) Map<String, String> columnMapping) {

        // 前置校验：文件格式
        validateFile(file);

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
            return Result.success(result);
        } catch (IOException e) {
            log.error("文件读取失败", e);
            throw new BusinessException(BizCode.EXCEL_PARSE_ERROR, "文件读取失败: " + e.getMessage());
        }
    }

    /**
     * 校验上传文件格式
     */
    private void validateFile(MultipartFile file) {
        if (file.isEmpty()) {
            throw new BusinessException(BizCode.EXCEL_EMPTY);
        }

        String originalFilename = file.getOriginalFilename();
        if (originalFilename == null || originalFilename.isBlank()) {
            throw new BusinessException(BizCode.EXCEL_FORMAT_ERROR);
        }

        String lowerName = originalFilename.toLowerCase();
        boolean validExt = Arrays.stream(ALLOWED_EXTENSIONS).anyMatch(lowerName::endsWith);
        if (!validExt) {
            throw new BusinessException(BizCode.EXCEL_FORMAT_ERROR,
                    "不支持的文件格式: " + originalFilename);
        }

        // 校验魔数（文件头签名）
        try {
            byte[] bytes = file.getBytes();
            if (bytes.length < 4) {
                throw new BusinessException(BizCode.EXCEL_EMPTY);
            }
            byte[] header = Arrays.copyOf(bytes, 4);
            boolean validMagic = Arrays.equals(header, XLSX_MAGIC) || Arrays.equals(header, XLS_MAGIC);
            if (!validMagic) {
                throw new BusinessException(BizCode.EXCEL_FORMAT_ERROR, "文件内容不是有效的 Excel 格式");
            }
        } catch (IOException e) {
            throw new BusinessException(BizCode.EXCEL_PARSE_ERROR, "文件读取校验失败");
        }
    }
}
