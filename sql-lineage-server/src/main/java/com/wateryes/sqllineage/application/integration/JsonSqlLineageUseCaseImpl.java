package com.wateryes.sqllineage.application.integration;

import com.wateryes.sqllineage.application.integration.model.IntegrationRequest;
import com.wateryes.sqllineage.application.integration.model.IntegrationResult;
import com.wateryes.sqllineage.application.lineage.AnalysisFlowNodeService;
import com.wateryes.sqllineage.application.lineage.AnalysisTaskService;
import com.wateryes.sqllineage.domain.excel.model.SqlGenerateConfig;
import com.wateryes.sqllineage.domain.json.model.JsonImportResult;
import com.wateryes.sqllineage.domain.json.model.JsonParseConfig;
import com.wateryes.sqllineage.domain.json.model.JsonStructureResult;
import com.wateryes.sqllineage.domain.json.port.JsonParserPort;
import com.wateryes.sqllineage.infrastructure.mq.LineageMessageProducer;
import com.wateryes.sqllineage.infrastructure.mq.SqlAnalysisMessage;
import com.wateryes.sqllineage.infrastructure.persistence.entity.AnalysisTaskEntity;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Service;
import org.springframework.web.multipart.MultipartFile;

import java.io.IOException;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;

/**
 * JSON 导入血缘分析用例实现（RocketMQ 异步版本）
 * <p>
 * 流程：解析 JSON 结构供前端选择 → 按选定路径解析 JSON → 生成 INSERT SQL →
 * 每条 SQL 发送到 RocketMQ → 返回。与 Excel 导入共享同一套 MQ 消费端和 StateGraph。
 *
 * @author wateryes
 */
@Service
public class JsonSqlLineageUseCaseImpl implements JsonSqlLineageUseCase {

    private static final Logger log = LoggerFactory.getLogger(JsonSqlLineageUseCaseImpl.class);

    @Autowired
    private JsonParserPort jsonParserService;

    @Autowired
    private AnalysisTaskService taskService;

    @Autowired
    private AnalysisFlowNodeService flowNodeService;

    @Autowired
    private LineageMessageProducer messageProducer;

    @Override
    public JsonStructureResult discoverStructure(MultipartFile file) {
        String fileName = file.getOriginalFilename();
        try {
            JsonStructureResult result = jsonParserService.discoverStructure(
                    file.getInputStream(), fileName);
            result.setFileSize(file.getSize());

            log.info("JSON 结构发现完成: fileName={}, totalSelectable={}",
                    fileName, result.getTotalSelectable());
            return result;
        } catch (IOException e) {
            log.error("JSON 文件读取失败: fileName={}", fileName, e);
            throw new RuntimeException("JSON 文件读取失败: " + e.getMessage(), e);
        }
    }

    @Override
    public IntegrationResult processJsonFile(MultipartFile file, IntegrationRequest request) {
        String jsonPath = request.getJsonPath();
        Map<String, String> mapping = request.getColumnMapping();
        if (mapping == null) {
            mapping = Map.of();
        }
        if (jsonPath == null || jsonPath.isBlank()) {
            throw new IllegalArgumentException("jsonPath 不能为空");
        }

        JsonParseConfig parseConfig = JsonParseConfig.builder()
                .jsonPath(jsonPath)
                .sqlTextField(request.getSqlTextField())
                .columnMapping(mapping)
                .build();

        String tableName = request.getTableName() != null ? request.getTableName() : "import_table";
        SqlGenerateConfig sqlConfig = SqlGenerateConfig.builder()
                .tableName(tableName)
                .ignoreNull(false)
                .build();

        // 1. 创建批处理任务
        String taskName = "JSON导入-" + file.getOriginalFilename();
        AnalysisTaskEntity task = taskService.createTask(taskName);
        String taskId = task.getTaskId();
        taskService.updateTaskStatus(taskId, "RUNNING");

        log.info("JSON 导入开始（MQ 异步）: taskId={}, fileName={}, jsonPath={}",
                taskId, file.getOriginalFilename(), jsonPath);

        try {
            // 2. 解析 JSON 生成 SQL
            long parseStart = System.currentTimeMillis();
            JsonImportResult jsonResult;
            try {
                jsonResult = jsonParserService.parseAndGenerateSql(
                        file.getInputStream(), parseConfig, sqlConfig);
            } catch (IOException e) {
                taskService.setTaskError(taskId, "JSON 解析失败: " + e.getMessage());
                log.error("JSON 解析失败: taskId={}", taskId, e);
                throw new RuntimeException("JSON 解析失败: " + e.getMessage(), e);
            }

            List<String> sqlStatements = jsonResult.getSqlStatements();
            if (sqlStatements == null || sqlStatements.isEmpty()) {
                taskService.updateTaskStatus(taskId, "COMPLETED");
                log.info("JSON 无有效 SQL 语句: taskId={}", taskId);
                return IntegrationResult.builder()
                        .taskId(taskId)
                        .jsonResult(jsonResult)
                        .build();
            }

            log.info("JSON 解析完成: taskId={}, SQL 数量={}, 耗时={}ms",
                    taskId, sqlStatements.size(), System.currentTimeMillis() - parseStart);

            // 3. 更新任务总计数
            taskService.incrementCounts(taskId, sqlStatements.size(), 0, 0, 0);

            // 4. 每条 SQL 发送到 RocketMQ
            List<SqlAnalysisMessage> messages = new ArrayList<>();
            for (int i = 0; i < sqlStatements.size(); i++) {
                messages.add(SqlAnalysisMessage.builder()
                        .taskId(taskId)
                        .sqlText(sqlStatements.get(i))
                        .sqlIndex(i)
                        .build());
            }
            messageProducer.sendBatch(messages);

            log.info("JSON 导入已提交到 RocketMQ: taskId={}, messageCount={}",
                    taskId, messages.size());

            return IntegrationResult.builder()
                    .taskId(taskId)
                    .jsonResult(jsonResult)
                    .build();

        } catch (Exception e) {
            String errorMsg = e.getMessage() != null ? e.getMessage() : "导入异常";
            taskService.setTaskError(taskId, errorMsg);
            log.error("JSON 导入异常: taskId={}", taskId, e);
            throw new RuntimeException("JSON 导入失败: " + errorMsg, e);
        }
    }
}
