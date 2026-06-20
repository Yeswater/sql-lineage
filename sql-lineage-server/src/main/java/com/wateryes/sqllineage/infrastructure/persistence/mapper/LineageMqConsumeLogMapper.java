package com.wateryes.sqllineage.infrastructure.persistence.mapper;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import com.wateryes.sqllineage.infrastructure.persistence.entity.LineageMqConsumeLogEntity;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;

import java.time.LocalDateTime;
import java.util.List;

/**
 * MQ 消费台账 Mapper
 */
@Mapper
public interface LineageMqConsumeLogMapper extends BaseMapper<LineageMqConsumeLogEntity> {

    /**
     * 按任务 ID 与 SQL 索引查询消费记录
     */
    LineageMqConsumeLogEntity selectByTaskAndIndex(@Param("taskId") String taskId,
                                                   @Param("sqlIndex") int sqlIndex);

    /**
     * 查询超时的 PROCESSING 记录（供超时重发调度器使用）
     */
    List<LineageMqConsumeLogEntity> selectStaleProcessing(@Param("deadline") LocalDateTime deadline,
                                                          @Param("limit") int limit);

    /**
     * 抢占超时记录：重置 started_at 并递增 retry_count
     *
     * @return 更新行数（1 表示抢占成功）
     */
    int reclaimStaleProcessing(@Param("id") Long id,
                               @Param("deadline") LocalDateTime deadline,
                               @Param("mqMsgId") String mqMsgId);
}
