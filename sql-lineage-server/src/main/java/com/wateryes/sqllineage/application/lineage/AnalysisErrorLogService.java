package com.wateryes.sqllineage.application.lineage;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.baomidou.mybatisplus.core.metadata.IPage;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import com.wateryes.sqllineage.infrastructure.persistence.entity.AnalysisErrorLogEntity;
import com.wateryes.sqllineage.infrastructure.persistence.mapper.AnalysisErrorLogMapper;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Propagation;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDateTime;
import java.util.List;
import java.util.Optional;

/**
 * 错误日志管理服务
 * <p>
 * 记录 SQL 解析失败的具体信息（错误类型、堆栈、重试状态），
 * 提供重试操作和查询能力。
 *
 * @author wateryes
 */
@Service
public class AnalysisErrorLogService {

    private static final Logger log = LoggerFactory.getLogger(AnalysisErrorLogService.class);

    /** SQL 文本截断最大长度 */
    private static final int SQL_TEXT_MAX_LENGTH = 4000;

    @Autowired
    private AnalysisErrorLogMapper errorLogMapper;

    /**
     * 记录错误日志（在新事务中执行，不受外层回滚影响）
     *
     * @param taskId       所属任务 ID
     * @param sqlText      原始 SQL 文本
     * @param sqlMd5       SQL MD5 值
     * @param errorType    错误类型
     * @param errorMessage 错误信息
     * @param stackTrace   异常堆栈（可选）
     */
    @Transactional(propagation = Propagation.REQUIRES_NEW)
    public AnalysisErrorLogEntity recordError(String taskId, String sqlText, String sqlMd5,
                                              String errorType, String errorMessage, String stackTrace) {
        String truncatedSql = sqlText != null && sqlText.length() > SQL_TEXT_MAX_LENGTH
                ? sqlText.substring(0, SQL_TEXT_MAX_LENGTH)
                : sqlText;

        AnalysisErrorLogEntity entity = AnalysisErrorLogEntity.builder()
                .taskId(taskId)
                .sqlText(truncatedSql)
                .sqlMd5(sqlMd5)
                .errorType(errorType)
                .errorMessage(errorMessage)
                .stackTrace(stackTrace)
                .retryCount(0)
                .maxRetry(3)
                .retryStatus("PENDING")
                .build();
        errorLogMapper.insert(entity);
        log.warn("记录 SQL 解析错误: taskId={}, errorType={}, sqlMd5={}", taskId, errorType, sqlMd5);
        return entity;
    }

    /**
     * 分页查询错误日志
     *
     * @param page        页码（1-indexed）
     * @param size        每页条数
     * @param retryStatus 重试状态过滤（可选）
     */
    public IPage<AnalysisErrorLogEntity> queryErrorLogs(int page, int size, String retryStatus) {
        Page<AnalysisErrorLogEntity> pageParam = new Page<>(page, size);
        return errorLogMapper.selectPageByOrderByCreatedAtDesc(pageParam, retryStatus);
    }

    /**
     * 根据 taskId 查询错误日志
     */
    public List<AnalysisErrorLogEntity> findByTaskId(String taskId) {
        return errorLogMapper.selectByTaskId(taskId);
    }

    /**
     * 根据 ID 查询
     */
    public Optional<AnalysisErrorLogEntity> findById(Long id) {
        return Optional.ofNullable(errorLogMapper.selectById(id));
    }

    /**
     * 标记为重试中
     */
    @Transactional(propagation = Propagation.REQUIRES_NEW)
    public void markRetrying(Long id) {
        errorLogMapper.updateRetryStatus(id, "RETRYING", null);
    }

    /**
     * 标记为已解决
     */
    @Transactional(propagation = Propagation.REQUIRES_NEW)
    public void markResolved(Long id) {
        errorLogMapper.updateRetryStatus(id, "RESOLVED", null);
    }

    /**
     * 标记为已废弃（超过最大重试次数）
     */
    @Transactional(propagation = Propagation.REQUIRES_NEW)
    public void markAbandoned(Long id) {
        errorLogMapper.updateRetryStatus(id, "ABANDONED", null);
    }

    /**
     * 获取待重试的错误日志列表
     */
    public List<AnalysisErrorLogEntity> findPendingRetry(String taskId) {
        return errorLogMapper.selectList(new LambdaQueryWrapper<AnalysisErrorLogEntity>()
                .eq(AnalysisErrorLogEntity::getRetryStatus, "PENDING")
                .eq(taskId != null, AnalysisErrorLogEntity::getTaskId, taskId)
                .orderByDesc(AnalysisErrorLogEntity::getCreatedAt));
    }
}
