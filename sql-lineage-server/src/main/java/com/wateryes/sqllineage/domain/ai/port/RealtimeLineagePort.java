package com.wateryes.sqllineage.domain.ai.port;

import com.wateryes.sqllineage.domain.ai.model.RealtimeLineageEvent;

import java.util.List;

/**
 * 实时血缘追踪端口——定义 CDC 事件处理和查询的契约
 *
 * @author wateryes
 */
public interface RealtimeLineagePort {

    /**
     * 持久化实时 SQL 事件
     *
     * @param event 实时事件
     */
    void saveEvent(RealtimeLineageEvent event);

    /**
     * 获取今日已处理的 SQL 数量
     *
     * @return 今日处理数
     */
    int countTodayProcessed();

    /**
     * 获取最新的 N 条实时 SQL 流记录
     *
     * @param page 页码
     * @param size 每页条数
     * @return 实时事件列表
     */
    List<RealtimeLineageEvent> getRecentSqlStream(int page, int size);

    /**
     * 统计实时 SQL 流总条数
     *
     * @return 总记录数
     */
    long countSqlStream();
}
