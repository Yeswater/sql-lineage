package com.wateryes.sqllineage.infrastructure.persistence.mapper;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import com.baomidou.mybatisplus.core.metadata.IPage;
import com.wateryes.sqllineage.infrastructure.persistence.entity.AnalysisErrorLogEntity;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;

import java.util.List;

/**
 * 错误日志 Mapper
 *
 * @author wateryes
 */
@Mapper
public interface AnalysisErrorLogMapper extends BaseMapper<AnalysisErrorLogEntity> {

    /**
     * 分页查询错误日志，按创建时间倒序
     *
     * @param page        分页参数
     * @param retryStatus 重试状态过滤（null 或空字符串时不过滤）
     */
    IPage<AnalysisErrorLogEntity> selectPageByOrderByCreatedAtDesc(IPage<?> page, @Param("retryStatus") String retryStatus);

    /**
     * 根据任务 ID 查询错误日志列表
     *
     * @param taskId 任务 ID
     */
    List<AnalysisErrorLogEntity> selectByTaskId(@Param("taskId") String taskId);

    /**
     * 更新重试状态和重试次数
     *
     * @param id          主键 ID
     * @param retryStatus 重试状态
     * @param retryCount  已重试次数
     */
    int updateRetryStatus(@Param("id") Long id, @Param("retryStatus") String retryStatus, @Param("retryCount") Integer retryCount);
}
