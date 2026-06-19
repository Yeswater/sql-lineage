package com.wateryes.sqllineage.infrastructure.ai.adapter;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.wateryes.sqllineage.domain.ai.model.RealtimeLineageEvent;
import com.wateryes.sqllineage.domain.ai.port.RealtimeLineagePort;
import com.wateryes.sqllineage.infrastructure.ai.persistence.entity.RealtimeSqlLogEntity;
import com.wateryes.sqllineage.infrastructure.ai.persistence.mapper.RealtimeSqlLogMapper;
import com.wateryes.sqllineage.infrastructure.config.RealtimeProperties;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Component;

import java.time.LocalDateTime;
import java.util.List;
import java.util.stream.Collectors;

/**
 * 实时血缘追踪适配器——实现 RealtimeLineagePort，操作 realtime_sql_log 表
 */
@Component
public class RealtimeLineageAdapter implements RealtimeLineagePort {

    @Autowired
    private RealtimeSqlLogMapper realtimeSqlLogMapper;

    @Autowired
    private RealtimeProperties realtimeProperties;

    @Override
    public void saveEvent(RealtimeLineageEvent event) {
        RealtimeSqlLogEntity entity = new RealtimeSqlLogEntity();
        entity.setSource(event.getSource());
        entity.setSqlText(event.getSqlText());
        entity.setDialect(event.getDialect());
        entity.setLatencyMs((int) event.getLatencyMs());
        entity.setCaptureTime(event.getCaptureTime());
        entity.setAnalysisId(event.getAnalysisId());
        entity.setGmtCreate(LocalDateTime.now());
        realtimeSqlLogMapper.insert(entity);
    }

    @Override
    public int countTodayProcessed() {
        return realtimeSqlLogMapper.countTodayProcessed();
    }

    @Override
    public List<RealtimeLineageEvent> getRecentSqlStream(int page, int size) {
        int maxRecords = realtimeProperties.getSqlStreamMaxRecords();
        int safePage = Math.max(page, 1);
        int safeSize = Math.max(size, 1);
        int offset = (safePage - 1) * safeSize;
        if (offset >= maxRecords) {
            return List.of();
        }
        int limit = Math.min(safeSize, maxRecords - offset);

        List<RealtimeSqlLogEntity> entities = realtimeSqlLogMapper.selectList(
                new LambdaQueryWrapper<RealtimeSqlLogEntity>()
                        .orderByDesc(RealtimeSqlLogEntity::getCaptureTime)
                        .orderByDesc(RealtimeSqlLogEntity::getId)
                        .last("LIMIT " + limit + " OFFSET " + offset));

        return entities.stream().map(this::toEvent).collect(Collectors.toList());
    }

    @Override
    public long countSqlStream() {
        long total = realtimeSqlLogMapper.selectCount(null);
        return Math.min(total, realtimeProperties.getSqlStreamMaxRecords());
    }

    private RealtimeLineageEvent toEvent(RealtimeSqlLogEntity entity) {
        RealtimeLineageEvent event = new RealtimeLineageEvent();
        event.setEventId(String.valueOf(entity.getId()));
        event.setSource(entity.getSource());
        event.setSqlText(entity.getSqlText());
        event.setDialect(entity.getDialect());
        event.setLatencyMs(entity.getLatencyMs() != null ? entity.getLatencyMs() : 0);
        event.setCaptureTime(entity.getCaptureTime());
        event.setAnalysisId(entity.getAnalysisId());
        return event;
    }
}
