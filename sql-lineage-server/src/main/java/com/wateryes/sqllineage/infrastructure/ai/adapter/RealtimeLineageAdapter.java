package com.wateryes.sqllineage.infrastructure.ai.adapter;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import com.wateryes.sqllineage.domain.ai.model.RealtimeLineageEvent;
import com.wateryes.sqllineage.domain.ai.port.RealtimeLineagePort;
import com.wateryes.sqllineage.infrastructure.ai.persistence.entity.RealtimeSqlLogEntity;
import com.wateryes.sqllineage.infrastructure.ai.persistence.mapper.RealtimeSqlLogMapper;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Component;

import java.util.List;
import java.util.stream.Collectors;

/**
 * 实时血缘追踪适配器——实现 RealtimeLineagePort，操作 realtime_sql_log 表
 *
 * @author wateryes
 */
@Component
public class RealtimeLineageAdapter implements RealtimeLineagePort {

    @Autowired
    private RealtimeSqlLogMapper realtimeSqlLogMapper;

    @Override
    public void saveEvent(RealtimeLineageEvent event) {
        RealtimeSqlLogEntity entity = new RealtimeSqlLogEntity();
        entity.setSource(event.getSource());
        entity.setSqlText(event.getSqlText());
        entity.setDialect(event.getDialect());
        entity.setLatencyMs((int) event.getLatencyMs());
        entity.setCaptureTime(event.getCaptureTime());
        entity.setAnalysisId(event.getAnalysisId());
        realtimeSqlLogMapper.insert(entity);
    }

    @Override
    public int countTodayProcessed() {
        return realtimeSqlLogMapper.countTodayProcessed();
    }

    @Override
    public List<RealtimeLineageEvent> getRecentSqlStream(int page, int size) {
        Page<RealtimeSqlLogEntity> pageResult = realtimeSqlLogMapper.selectPage(
                new Page<>(page, size),
                new LambdaQueryWrapper<RealtimeSqlLogEntity>()
                        .orderByDesc(RealtimeSqlLogEntity::getGmtCreate));

        return pageResult.getRecords().stream().map(e -> {
            RealtimeLineageEvent event = new RealtimeLineageEvent();
            event.setEventId(String.valueOf(e.getId()));
            event.setSource(e.getSource());
            event.setSqlText(e.getSqlText());
            event.setDialect(e.getDialect());
            event.setLatencyMs(e.getLatencyMs() != null ? e.getLatencyMs() : 0);
            event.setCaptureTime(e.getCaptureTime());
            event.setAnalysisId(e.getAnalysisId());
            return event;
        }).collect(Collectors.toList());
    }
}
