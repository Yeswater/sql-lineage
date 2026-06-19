package com.wateryes.sqllineage.infrastructure.ai.adapter;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.wateryes.sqllineage.domain.ai.model.RealtimeLineageEvent;
import com.wateryes.sqllineage.infrastructure.ai.persistence.entity.RealtimeSqlLogEntity;
import com.wateryes.sqllineage.infrastructure.ai.persistence.mapper.RealtimeSqlLogMapper;
import com.wateryes.sqllineage.infrastructure.config.RealtimeProperties;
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
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
@DisplayName("RealtimeLineageAdapter 实时血缘适配器测试")
class RealtimeLineageAdapterTest {

    @Mock
    private RealtimeSqlLogMapper realtimeSqlLogMapper;

    @Mock
    private RealtimeProperties realtimeProperties;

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
        assertNotNull(entity.getGmtCreate());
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
        when(realtimeProperties.getSqlStreamMaxRecords()).thenReturn(200);
        RealtimeSqlLogEntity entity = new RealtimeSqlLogEntity();
        entity.setId(1L);
        entity.setSource("test-pg");
        entity.setSqlText("SELECT 1");
        entity.setDialect("postgres");
        entity.setLatencyMs(100);
        entity.setCaptureTime(LocalDateTime.now());

        when(realtimeSqlLogMapper.selectList(any(LambdaQueryWrapper.class)))
                .thenReturn(List.of(entity));

        List<RealtimeLineageEvent> events = adapter.getRecentSqlStream(1, 10);

        assertEquals(1, events.size());
        assertEquals("test-pg", events.get(0).getSource());
        assertEquals("SELECT 1", events.get(0).getSqlText());
        assertEquals(100, events.get(0).getLatencyMs());
    }

    @Test
    @DisplayName("getRecentSqlStream 超出 200 条窗口应返回空列表")
    void getRecentSqlStreamBeyondWindow() {
        when(realtimeProperties.getSqlStreamMaxRecords()).thenReturn(200);
        List<RealtimeLineageEvent> events = adapter.getRecentSqlStream(21, 10);

        assertTrue(events.isEmpty());
        verify(realtimeSqlLogMapper, never()).selectList(any());
    }

    @Test
    @DisplayName("countSqlStream 应封顶为 200")
    void countSqlStreamCapped() {
        when(realtimeProperties.getSqlStreamMaxRecords()).thenReturn(200);
        when(realtimeSqlLogMapper.selectCount(null)).thenReturn(898L);

        assertEquals(200L, adapter.countSqlStream());
    }

    @Test
    @DisplayName("countSqlStream 不足 200 时返回实际条数")
    void countSqlStreamActual() {
        when(realtimeProperties.getSqlStreamMaxRecords()).thenReturn(200);
        when(realtimeSqlLogMapper.selectCount(null)).thenReturn(15L);

        assertEquals(15L, adapter.countSqlStream());
    }
}
