package com.wateryes.sqllineage.ai.infrastructure.adapter;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import com.wateryes.sqllineage.ai.domain.model.RealtimeLineageEvent;
import com.wateryes.sqllineage.ai.infrastructure.persistence.entity.RealtimeSqlLogEntity;
import com.wateryes.sqllineage.ai.infrastructure.persistence.mapper.RealtimeSqlLogMapper;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.Captor;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.time.LocalDateTime;
import java.util.List;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyInt;
import static org.mockito.Mockito.*;

/**
 * RealtimeLineageAdapter 单元测试
 * <p>
 * 覆盖：保存事件、统计今日处理数、查询实时 SQL 流
 */
@ExtendWith(MockitoExtension.class)
@DisplayName("RealtimeLineageAdapter 实时血缘适配器测试")
class RealtimeLineageAdapterTest {

    @Mock
    private RealtimeSqlLogMapper realtimeSqlLogMapper;

    @InjectMocks
    private RealtimeLineageAdapter adapter;

    @Captor
    private ArgumentCaptor<RealtimeSqlLogEntity> entityCaptor;

    @Test
    @DisplayName("saveEvent 应持久化实时事件")
    void saveEvent() {
        RealtimeLineageEvent event = new RealtimeLineageEvent();
        event.setSource("test-pg");
        event.setSqlText("SELECT 1");
        event.setDialect("postgres");
        event.setLatencyMs(150);
        event.setCaptureTime(LocalDateTime.now());
        event.setAnalysisId(1L);

        adapter.saveEvent(event);

        verify(realtimeSqlLogMapper).insert(entityCaptor.capture());
        RealtimeSqlLogEntity entity = entityCaptor.getValue();
        assertEquals("test-pg", entity.getSource());
        assertEquals("SELECT 1", entity.getSqlText());
        assertEquals(Integer.valueOf(150), entity.getLatencyMs());
        assertEquals(1L, entity.getAnalysisId());
    }

    @Test
    @DisplayName("countTodayProcessed 应返回今日处理数")
    void countTodayProcessed() {
        when(realtimeSqlLogMapper.countTodayProcessed()).thenReturn(42);

        int count = adapter.countTodayProcessed();

        assertEquals(42, count);
    }

    @Test
    @DisplayName("getRecentSqlStream 应返回分页事件列表")
    void getRecentSqlStream() {
        RealtimeSqlLogEntity entity = new RealtimeSqlLogEntity();
        entity.setId(1L);
        entity.setSource("test-pg");
        entity.setSqlText("SELECT 1");
        entity.setDialect("postgres");
        entity.setLatencyMs(100);
        entity.setCaptureTime(LocalDateTime.now());

        Page<RealtimeSqlLogEntity> pageResult = new Page<>(1, 20);
        pageResult.setRecords(List.of(entity));
        when(realtimeSqlLogMapper.selectPage(any(Page.class), any(LambdaQueryWrapper.class)))
                .thenReturn(pageResult);

        List<RealtimeLineageEvent> events = adapter.getRecentSqlStream(1, 20);

        assertEquals(1, events.size());
        assertEquals("test-pg", events.get(0).getSource());
        assertEquals("SELECT 1", events.get(0).getSqlText());
        assertEquals(100, events.get(0).getLatencyMs());
    }

    @Test
    @DisplayName("getRecentSqlStream 无数据应返回空列表")
    void getRecentSqlStreamEmpty() {
        Page<RealtimeSqlLogEntity> pageResult = new Page<>(1, 20);
        pageResult.setRecords(List.of());
        when(realtimeSqlLogMapper.selectPage(any(Page.class), any(LambdaQueryWrapper.class)))
                .thenReturn(pageResult);

        List<RealtimeLineageEvent> events = adapter.getRecentSqlStream(1, 20);

        assertTrue(events.isEmpty());
    }
}
