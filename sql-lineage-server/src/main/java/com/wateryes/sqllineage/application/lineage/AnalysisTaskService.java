package com.wateryes.sqllineage.application.lineage;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.baomidou.mybatisplus.core.conditions.update.LambdaUpdateWrapper;
import com.baomidou.mybatisplus.core.metadata.IPage;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import com.wateryes.sqllineage.domain.lineage.model.AnalysisTask;
import com.wateryes.sqllineage.infrastructure.persistence.entity.AnalysisTaskEntity;
import com.wateryes.sqllineage.infrastructure.persistence.mapper.AnalysisTaskMapper;
import com.wateryes.sqllineage.infrastructure.websocket.RealtimePushService;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Propagation;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDateTime;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

/**
 * 批处理任务跟踪服务
 * <p>
 * 管理 Excel 导入或多 SQL 批次的执行状态，
 * 每个批次对应一个 {@link AnalysisTask}，跟踪总条数、成功/失败/跳过数。
 *
 * @author wateryes
 */
@Service
public class AnalysisTaskService {

    private static final Logger log = LoggerFactory.getLogger(AnalysisTaskService.class);

    @Autowired
    private AnalysisTaskMapper taskMapper;

    @Autowired(required = false)
    private RealtimePushService realtimePushService;

    /**
     * 创建新任务
     *
     * @param taskName 任务名称（如文件名）
     * @return 创建后的任务实体
     */
    @Transactional(propagation = Propagation.REQUIRES_NEW)
    public AnalysisTaskEntity createTask(String taskName) {
        String taskId = UUID.randomUUID().toString().replace("-", "");
        AnalysisTaskEntity entity = AnalysisTaskEntity.builder()
                .taskId(taskId)
                .taskName(taskName)
                .totalCount(0)
                .successCount(0)
                .failedCount(0)
                .skippedCount(0)
                .taskStatus("PENDING")
                .startedAt(LocalDateTime.now())
                .build();
        taskMapper.insert(entity);
        log.info("创建批处理任务: taskId={}, taskName={}", taskId, taskName);
        return entity;
    }

    /**
     * 更新任务状态
     */
    @Transactional(propagation = Propagation.REQUIRES_NEW)
    public void updateTaskStatus(String taskId, String taskStatus) {
        taskMapper.update(null, new LambdaUpdateWrapper<AnalysisTaskEntity>()
                .eq(AnalysisTaskEntity::getTaskId, taskId)
                .set(AnalysisTaskEntity::getTaskStatus, taskStatus)
                .set(taskStatus.equals("COMPLETED") || taskStatus.equals("FAILED")
                                || taskStatus.equals("COMPLETED_WITH_ERRORS"),
                        AnalysisTaskEntity::getCompletedAt, LocalDateTime.now()));
        findByTaskId(taskId).ifPresent(this::pushProgressIfPresent);
    }

    /**
     * 批处理全部子任务结束后标记父任务完成并推送进度
     *
     * @param taskId 批次任务 ID
     */
    @Transactional(propagation = Propagation.REQUIRES_NEW)
    public void finalizeBatchTask(String taskId) {
        AnalysisTaskEntity entity = taskMapper.selectOne(
                new LambdaQueryWrapper<AnalysisTaskEntity>().eq(AnalysisTaskEntity::getTaskId, taskId));
        if (entity == null) {
            return;
        }
        int done = entity.getSuccessCount() + entity.getFailedCount() + entity.getSkippedCount();
        if (entity.getTotalCount() > 0 && done >= entity.getTotalCount()
                && ("RUNNING".equals(entity.getTaskStatus()) || "PENDING".equals(entity.getTaskStatus()))) {
            String finalStatus = entity.getFailedCount() > 0 ? "COMPLETED_WITH_ERRORS" : "COMPLETED";
            updateTaskStatus(taskId, finalStatus);
            log.info("批处理任务全部子任务完成: taskId={}, status={}, total={}, done={}",
                    taskId, finalStatus, entity.getTotalCount(), done);
        }
    }

    /**
     * 设置任务总计数（批处理开始前调用）
     */
    @Transactional(propagation = Propagation.REQUIRES_NEW)
    public void setTotalCount(String taskId, int total) {
        taskMapper.update(null, new LambdaUpdateWrapper<AnalysisTaskEntity>()
                .eq(AnalysisTaskEntity::getTaskId, taskId)
                .set(AnalysisTaskEntity::getTotalCount, total));
    }

    /**
     * 递增任务计数，并在所有 SQL 处理完毕后自动标记完成
     *
     * @param taskId 任务 ID
     * @param total  递增总数
     * @param success 递增成功数
     * @param failed  递增失败数
     * @param skipped 递增跳过数
     */
    @Transactional(propagation = Propagation.REQUIRES_NEW)
    public void incrementCounts(String taskId, int total, int success, int failed, int skipped) {
        AnalysisTaskEntity entity = taskMapper.selectOne(
                new LambdaQueryWrapper<AnalysisTaskEntity>().eq(AnalysisTaskEntity::getTaskId, taskId));
        if (entity != null) {
            entity.setTotalCount(entity.getTotalCount() + total);
            entity.setSuccessCount(entity.getSuccessCount() + success);
            entity.setFailedCount(entity.getFailedCount() + failed);
            entity.setSkippedCount(entity.getSkippedCount() + skipped);
            taskMapper.updateById(entity);

            // 自动标记完成：成功+失败+跳过 >= 总数，且不是 PENDING（总计=0 或还未初始化）
            int done = entity.getSuccessCount() + entity.getFailedCount() + entity.getSkippedCount();
            if (entity.getTotalCount() > 0 && done >= entity.getTotalCount()
                    && "RUNNING".equals(entity.getTaskStatus())) {
                String finalStatus = entity.getFailedCount() > 0 ? "COMPLETED_WITH_ERRORS" : "COMPLETED";
                updateTaskStatus(taskId, finalStatus);
                log.info("MQ 任务自动完成: taskId={}, status={}, total={}, success={}, failed={}",
                        taskId, finalStatus, entity.getTotalCount(),
                        entity.getSuccessCount(), entity.getFailedCount());
            }
            pushProgressIfPresent(entity);
        }
    }

    private void pushProgressIfPresent(AnalysisTaskEntity entity) {
        if (realtimePushService != null && entity != null) {
            realtimePushService.pushImportProgress(entity);
        }
    }

    /**
     * 设置任务级错误信息
     */
    @Transactional(propagation = Propagation.REQUIRES_NEW)
    public void setTaskError(String taskId, String errorMessage) {
        taskMapper.update(null, new LambdaUpdateWrapper<AnalysisTaskEntity>()
                .eq(AnalysisTaskEntity::getTaskId, taskId)
                .set(AnalysisTaskEntity::getErrorMessage, errorMessage)
                .set(AnalysisTaskEntity::getTaskStatus, "FAILED")
                .set(AnalysisTaskEntity::getCompletedAt, LocalDateTime.now()));
    }

    /**
     * 根据 taskId 查询任务
     */
    public Optional<AnalysisTaskEntity> findByTaskId(String taskId) {
        return Optional.ofNullable(
                taskMapper.selectOne(new LambdaQueryWrapper<AnalysisTaskEntity>()
                        .eq(AnalysisTaskEntity::getTaskId, taskId)));
    }

    /**
     * 分页查询任务列表，按创建时间倒序
     *
     * @param page 页码（1-indexed）
     * @param size 每页条数
     */
    public IPage<AnalysisTaskEntity> listRecent(int page, int size) {
        Page<AnalysisTaskEntity> pageParam = new Page<>(page, size);
        return taskMapper.selectPage(pageParam, new LambdaQueryWrapper<AnalysisTaskEntity>()
                .orderByDesc(AnalysisTaskEntity::getCreatedAt));
    }
}
