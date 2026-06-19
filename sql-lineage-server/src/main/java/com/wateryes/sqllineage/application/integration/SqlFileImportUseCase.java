package com.wateryes.sqllineage.application.integration;

import com.wateryes.sqllineage.application.integration.model.SqlFileImportResult;
import com.wateryes.sqllineage.application.lineage.AnalysisTaskService;
import com.wateryes.sqllineage.application.lineage.port.LineageAnalysisPort;
import com.wateryes.sqllineage.domain.shared.BizCode;
import com.wateryes.sqllineage.domain.shared.BusinessException;
import com.wateryes.sqllineage.infrastructure.mq.LineageMessageProducer;
import com.wateryes.sqllineage.infrastructure.mq.SqlAnalysisMessage;
import com.wateryes.sqllineage.infrastructure.persistence.entity.AnalysisTaskEntity;
import com.wateryes.sqllineage.infrastructure.util.SqlSplitter;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Service;
import org.springframework.web.multipart.MultipartFile;

import java.io.IOException;
import java.util.ArrayList;
import java.util.List;

/**
 * SQL 文件批量导入用例——将 .sql 文件中的 SQL 导入并进行血缘分析
 * <p>
 * 通过 SqlSplitter 拆分文件内容，对每条 SQL 调用 LineageAnalysisPort 进行分析
 * 或通过 RocketMQ 异步发送。同时记录导入任务到 analysis_task 表。
 *
 * @author wateryes
 */
@Service
public class SqlFileImportUseCase {

    private static final Logger log = LoggerFactory.getLogger(SqlFileImportUseCase.class);

    private final SqlSplitter sqlSplitter;
    private final AnalysisTaskService taskService;
    private final LineageMessageProducer messageProducer;

    public SqlFileImportUseCase(SqlSplitter sqlSplitter,
                                AnalysisTaskService taskService,
                                LineageMessageProducer messageProducer) {
        this.sqlSplitter = sqlSplitter;
        this.taskService = taskService;
        this.messageProducer = messageProducer;
    }

    /**
     * 导入 SQL 文件并进行血缘分析
     *
     * @param file     上传的 .sql 文件
     * @param enableAi 是否启用 AI 分析（true=异步 MQ 发送，false=仅拆分返回）
     * @return 导入结果（任务 ID、语句数量、文件名）
     */
    public SqlFileImportResult importSqlFile(MultipartFile file, boolean enableAi) {
        // 1. 校验文件
        validateFile(file);

        // 2. 拆分为独立 SQL 语句
        List<String> sqlStatements;
        try {
            sqlStatements = sqlSplitter.split(file.getInputStream());
        } catch (IOException e) {
            throw new BusinessException(BizCode.EXCEL_PARSE_ERROR, "文件读取失败: " + e.getMessage());
        }

        if (sqlStatements.isEmpty()) {
            throw new BusinessException(BizCode.SQL_EMPTY, "文件中未找到有效的 SQL 语句");
        }

        // 3. 创建批处理任务
        String taskName = "SQL文件导入-" + file.getOriginalFilename();
        AnalysisTaskEntity task = taskService.createTask(taskName);
        String taskId = task.getTaskId();
        taskService.updateTaskStatus(taskId, "RUNNING");

        log.info("SQL 文件导入开始: taskId={}, fileName={}, sqlCount={}, enableAi={}",
                taskId, file.getOriginalFilename(), sqlStatements.size(), enableAi);

        try {
            // 4. 更新任务总计数
            taskService.setTotalCount(taskId, sqlStatements.size());

            // 5. 发送到 RocketMQ 异步处理
            List<SqlAnalysisMessage> messages = new ArrayList<>();
            for (int i = 0; i < sqlStatements.size(); i++) {
                messages.add(SqlAnalysisMessage.builder()
                        .taskId(taskId)
                        .sqlText(sqlStatements.get(i))
                        .sqlIndex(i)
                        .enableAi(enableAi)
                        .build());
            }
            messageProducer.sendBatch(messages);

            log.info("SQL 文件导入已提交到 RocketMQ: taskId={}, messageCount={}", taskId, messages.size());

            return new SqlFileImportResult(taskId, sqlStatements.size(), file.getOriginalFilename());

        } catch (Exception e) {
            String errorMsg = e.getMessage() != null ? e.getMessage() : "导入异常";
            taskService.setTaskError(taskId, errorMsg);
            log.error("SQL 文件导入异常: taskId={}", taskId, e);
            throw new BusinessException(BizCode.INTERNAL_ERROR, "SQL 文件导入失败: " + errorMsg);
        }
    }

    /**
     * 校验上传文件
     */
    private void validateFile(MultipartFile file) {
        if (file == null || file.isEmpty()) {
            throw new BusinessException(BizCode.EXCEL_EMPTY, "文件不能为空");
        }
        String filename = file.getOriginalFilename();
        if (filename == null || !filename.toLowerCase().endsWith(".sql")) {
            throw new BusinessException(BizCode.EXCEL_FORMAT_ERROR, "仅支持 .sql 文件");
        }
    }
}
