package com.wateryes.sqllineage.infrastructure.persistence.mapper;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import com.wateryes.sqllineage.infrastructure.persistence.entity.AnalysisTaskEntity;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;

/**
 * 批处理任务 Mapper
 *
 * @author wateryes
 */
@Mapper
public interface AnalysisTaskMapper extends BaseMapper<AnalysisTaskEntity> {

    /**
     * 原子递增任务计数（避免 MQ 并发读-改-写丢失）
     *
     * @param taskId  任务 ID
     * @param total   递增总数
     * @param success 递增成功数
     * @param failed  递增失败数
     * @param skipped 递增跳过数
     * @return 影响行数
     */
    int incrementCounts(@Param("taskId") String taskId,
                        @Param("total") int total,
                        @Param("success") int success,
                        @Param("failed") int failed,
                        @Param("skipped") int skipped);
}
