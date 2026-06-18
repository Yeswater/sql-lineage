package com.wateryes.sqllineage.application.integration;

import com.wateryes.sqllineage.application.excel.port.ExcelParserPort;
import com.wateryes.sqllineage.application.integration.model.IntegrationRequest;
import com.wateryes.sqllineage.application.integration.model.IntegrationResult;
import com.wateryes.sqllineage.application.lineage.AnalysisFlowNodeService;
import com.wateryes.sqllineage.application.lineage.AnalysisTaskService;
import com.wateryes.sqllineage.application.lineage.port.LineageAnalysisPort;
import com.wateryes.sqllineage.domain.excel.model.ExcelImportResult;
import com.wateryes.sqllineage.domain.excel.model.ExcelParseConfig;
import com.wateryes.sqllineage.domain.excel.model.SqlGenerateConfig;
import com.wateryes.sqllineage.domain.lineage.model.SqlLineageResult;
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
 * Excel 导入血缘分析用例实现（RocketMQ 异步版本）
 * <p>
 * 流程：解析 Excel → 生成 INSERT SQL → 每条 SQL 发送到 RocketMQ → 返回。
 * 消费者端异步执行 StateGraph 血缘分析，前端通过流程跟踪页面查看进度。
 * <p>
 * 优点：大文件导入不阻塞 HTTP 请求，并发量通过线程池监控页面动态调整。
 *
 * @author wateryes
 */
@Service
public class ExcelSqlLineageUseCaseImpl implements ExcelSqlLineageUseCase {

    private static final Logger log = LoggerFactory.getLogger(ExcelSqlLineageUseCaseImpl.class);

    @Autowired
    private ExcelParserPort excelParserService;

    @Autowired
    private LineageAnalysisPort sqlLineageService;

    @Autowired
    private AnalysisTaskService taskService;

    @Autowired
    private AnalysisFlowNodeService flowNodeService;

    @Autowired
    private LineageMessageProducer messageProducer;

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

        // 1. 创建批处理任务
        String taskName = "Excel导入-" + file.getOriginalFilename();
        AnalysisTaskEntity task = taskService.createTask(taskName);
        String taskId = task.getTaskId();
        taskService.updateTaskStatus(taskId, "RUNNING");

        log.info("Excel 导入开始（MQ 异步）: taskId={}, fileName={}", taskId, file.getOriginalFilename());

        try {
            // 2. 解析 Excel 生成 SQL
            long parseStart = System.currentTimeMillis();
            ExcelImportResult excelResult;
            try {
                excelResult = excelParserService.parseAndGenerateSql(
                        file.getInputStream(), parseConfig, sqlConfig);
            } catch (IOException e) {
                taskService.setTaskError(taskId, "Excel 解析失败: " + e.getMessage());
                log.error("Excel 解析失败: taskId={}", taskId, e);
                throw new RuntimeException("Excel 解析失败: " + e.getMessage(), e);
            }

            List<String> sqlStatements = excelResult.getSqlStatements();
            if (sqlStatements == null || sqlStatements.isEmpty()) {
                taskService.updateTaskStatus(taskId, "COMPLETED");
                log.info("Excel 无有效 SQL 语句: taskId={}", taskId);
                return IntegrationResult.builder()
                        .taskId(taskId)
                        .excelResult(excelResult)
                        .build();
            }

            log.info("Excel 解析完成: taskId={}, SQL 数量={}, 耗时={}ms",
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

            log.info("Excel 导入已提交到 RocketMQ: taskId={}, messageCount={}",
                    taskId, messages.size());

            return IntegrationResult.builder()
                    .taskId(taskId)
                    .excelResult(excelResult)
                    .build();

        } catch (Exception e) {
            String errorMsg = e.getMessage() != null ? e.getMessage() : "导入异常";
            taskService.setTaskError(taskId, errorMsg);
            log.error("Excel 导入异常: taskId={}", taskId, e);
            throw new RuntimeException("Excel 导入失败: " + errorMsg, e);
        }
    }

    @Override
    public IntegrationResult processSqlText(String sqlText) {
        // 单条 SQL 文本分析保持同步调用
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
