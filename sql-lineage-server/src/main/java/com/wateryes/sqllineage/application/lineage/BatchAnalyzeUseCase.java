package com.wateryes.sqllineage.application.lineage;

import com.wateryes.sqllineage.domain.shared.BizCode;
import com.wateryes.sqllineage.domain.shared.BusinessException;
import com.wateryes.sqllineage.interfaces.rest.dto.BatchAnalyzeRequest;
import com.wateryes.sqllineage.interfaces.rest.dto.BatchAnalyzeResponse;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Service;

import java.util.List;
import java.util.stream.Collectors;

/**
 * 批量 SQL 血缘分析用例——校验入参并异步提交编排服务
 */
@Service
public class BatchAnalyzeUseCase {

    /** 单次批量分析 SQL 条数上限 */
    private static final int MAX_BATCH_SIZE = 500;

    /** 单条 SQL 最大长度 */
    private static final int MAX_SQL_LENGTH = 100_000;

    @Autowired
    private SqlLineageOrchestratorService orchestratorService;

    /**
     * 提交批量分析任务（异步执行，立即返回 taskId）
     *
     * @param request 批量分析请求
     * @return 任务摘要
     */
    public BatchAnalyzeResponse submit(BatchAnalyzeRequest request) {
        if (request == null || request.getSqlTexts() == null || request.getSqlTexts().isEmpty()) {
            throw new BusinessException(BizCode.SQL_EMPTY, "sqlTexts 不能为空");
        }

        List<String> sqlTexts = request.getSqlTexts().stream()
                .filter(s -> s != null && !s.isBlank())
                .map(String::trim)
                .filter(com.wateryes.sqllineage.infrastructure.util.SqlStatementValidator::isLikelySql)
                .collect(Collectors.toList());

        if (sqlTexts.isEmpty()) {
            throw new BusinessException(BizCode.SQL_EMPTY, "未找到有效的 SQL 语句");
        }
        if (sqlTexts.size() > MAX_BATCH_SIZE) {
            throw new BusinessException(BizCode.PARAM_ERROR,
                    "单次批量分析最多 " + MAX_BATCH_SIZE + " 条 SQL");
        }

        for (int i = 0; i < sqlTexts.size(); i++) {
            if (sqlTexts.get(i).length() > MAX_SQL_LENGTH) {
                throw new BusinessException(BizCode.PARAM_ERROR,
                        "第 " + (i + 1) + " 条 SQL 超过最大长度 " + MAX_SQL_LENGTH);
            }
        }

        String taskName = request.getTaskName() != null && !request.getTaskName().isBlank()
                ? request.getTaskName().trim()
                : "批量分析-" + sqlTexts.size() + "条";

        String taskId = orchestratorService.submitBatchAnalyzeAsync(sqlTexts, taskName);

        return BatchAnalyzeResponse.builder()
                .taskId(taskId)
                .totalCount(sqlTexts.size())
                .status("RUNNING")
                .build();
    }
}
