package com.wateryes.sqllineage.interfaces.rest;

import com.wateryes.sqllineage.domain.shared.BizCode;
import com.wateryes.sqllineage.domain.shared.BusinessException;
import com.wateryes.sqllineage.domain.shared.Result;
import com.wateryes.sqllineage.application.integration.model.IntegrationRequest;
import com.wateryes.sqllineage.application.integration.model.IntegrationResult;
import com.wateryes.sqllineage.application.integration.model.SqlFileImportResult;
import com.wateryes.sqllineage.application.integration.DatabaseImportUseCase;
import com.wateryes.sqllineage.application.integration.ExcelSqlLineageUseCase;
import com.wateryes.sqllineage.application.integration.JsonSqlLineageUseCase;
import com.wateryes.sqllineage.application.integration.SqlFileImportUseCase;
import com.wateryes.sqllineage.application.lineage.TaskQueryUseCase;
import com.wateryes.sqllineage.domain.json.model.JsonStructureResult;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.http.MediaType;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.multipart.MultipartFile;

import java.util.Map;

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
    private JsonSqlLineageUseCase jsonSqlLineageUseCase;

    @Autowired
    private DatabaseImportUseCase databaseImportService;

    @Autowired
    private SqlFileImportUseCase sqlFileImportUseCase;

    @Autowired
    private TaskQueryUseCase taskQueryUseCase;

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

    // ==================== JSON 导入 ====================

    /**
     * 发现 JSON 文件中的可用数据结构
     * <p>
     * 上传 JSON 文件后，返回树形结构+展平路径列表，供前端选用数据源。
     * 前端据此渲染路径选择器，类似 Excel 选 Sheet 的体验。
     */
    @PostMapping(value = "/json-structure", consumes = MediaType.MULTIPART_FORM_DATA_VALUE)
    public Result<JsonStructureResult> discoverJsonStructure(@RequestParam("file") MultipartFile file) {
        if (file.isEmpty()) {
            throw new BusinessException(BizCode.EXCEL_EMPTY);
        }
        JsonStructureResult result = jsonSqlLineageUseCase.discoverStructure(file);
        return Result.success(result);
    }

    /**
     * JSON 上传 → SQL 生成 → 血缘分析
     * <p>
     * 按用户选定的 JSON Path 解析数组元素，生成 INSERT SQL 后发送到 RocketMQ 异步处理。
     * 流程与 Excel 导入一致，共享 MQ 消费端和 StateGraph。
     */
    @PostMapping(value = "/json-lineage", consumes = MediaType.MULTIPART_FORM_DATA_VALUE)
    public Result<IntegrationResult> jsonToLineage(
            @RequestParam("file") MultipartFile file,
            @RequestParam("jsonPath") String jsonPath,
            @RequestParam(value = "tableName", required = false, defaultValue = "import_table") String tableName,
            @RequestParam(value = "sqlTextField", required = false) String sqlTextField) {

        if (file.isEmpty()) {
            throw new BusinessException(BizCode.EXCEL_EMPTY);
        }
        if (jsonPath == null || jsonPath.isBlank()) {
            throw new BusinessException(BizCode.SQL_EMPTY, "jsonPath 不能为空");
        }

        IntegrationRequest request = IntegrationRequest.builder()
                .jsonPath(jsonPath)
                .tableName(tableName)
                .sqlTextField(sqlTextField)
                .build();

        IntegrationResult result = jsonSqlLineageUseCase.processJsonFile(file, request);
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

    // ==================== SQL 文件导入 ====================

    /**
     * SQL 文件批量导入——上传 .sql 文件，拆分后进行血缘分析
     * <p>
     * 支持 multipart/form-data 格式上传，文件中的每条 SQL 语句
     * 将通过 RocketMQ 异步发送进行血缘分析。
     *
     * @param file     上传的 .sql 文件
     * @param enableAi 是否启用 AI 分析（可选，默认 true）
     * @return 包含 taskId、totalStatements、fileName 的响应
     */
    @PostMapping(value = "/sql-file", consumes = MediaType.MULTIPART_FORM_DATA_VALUE)
    public Result<Map<String, Object>> importSqlFile(
            @RequestParam("file") MultipartFile file,
            @RequestParam(value = "enableAi", required = false, defaultValue = "true") boolean enableAi) {

        if (file.isEmpty()) {
            throw new BusinessException(BizCode.EXCEL_EMPTY);
        }

        SqlFileImportResult importResult = sqlFileImportUseCase.importSqlFile(file, enableAi);
        Map<String, Object> result = new java.util.HashMap<>();
        result.put("taskId", importResult.getTaskId());
        result.put("totalStatements", importResult.getTotalStatements());
        result.put("fileName", importResult.getFileName());
        result.put("message", "SQL 文件已提交分析");
        return Result.success(result);
    }

    /**
     * 查询导入任务状态（与 system/tasks 对齐的别名端点）
     *
     * @param taskId 任务 ID
     * @return 任务详情
     */
    @GetMapping("/tasks/{taskId}")
    public Result<Map<String, Object>> getTaskDetail(@PathVariable String taskId) {
        return taskQueryUseCase.getTaskDetail(taskId)
                .map(Result::success)
                .orElseGet(() -> Result.notFound("任务不存在: " + taskId));
    }
}
