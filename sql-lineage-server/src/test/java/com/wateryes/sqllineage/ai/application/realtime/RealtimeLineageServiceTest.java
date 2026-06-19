package com.wateryes.sqllineage.ai.application.realtime;

import com.wateryes.sqllineage.ai.domain.model.RealtimeLineageEvent;
import com.wateryes.sqllineage.ai.domain.port.RealtimeLineagePort;
import com.wateryes.sqllineage.application.lineage.port.LineageAnalysisPort;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.util.List;
import java.util.Map;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.Mockito.*;

/**
 * RealtimeLineageService 单元测试
 * <p>
 * 覆盖：CDC 模拟事件、事件处理、统计查询、SQL 流查询、空数据场景
 */
@ExtendWith(MockitoExtension.class)
@DisplayName("RealtimeLineageService 实时血缘追踪服务测试")
class RealtimeLineageServiceTest {

    @Mock
    private RealtimeLineagePort realtimeLineagePort;

    @Mock
    private LineageAnalysisPort lineageAnalysisPort;

    @InjectMocks
    private RealtimeLineageService service;

    @BeforeEach
    void setUp() {
        // 确保测试隔离
    }

    @Test
    @DisplayName("simulateCdcEvent 应产生模拟事件并入队")
    void simulateCdcEvent() {
        service.simulateCdcEvent();

        Map<String, Object> stats = service.getStats();
        assertEquals(1, stats.get("pendingQueueSize"));
        assertFalse((Boolean) stats.get("connected"));
    }

    @Test
    @DisplayName("processPendingEvents 应消费队列事件并保存")
    void processPendingEvents() {
        service.simulateCdcEvent();
        when(lineageAnalysisPort.analyzeLineage(anyString())).thenReturn(null);

        service.processPendingEvents();

        Map<String, Object> stats = service.getStats();
        assertEquals(0, stats.get("pendingQueueSize"));
        assertTrue((Boolean) stats.get("connected"));
        verify(realtimeLineagePort).saveEvent(any(RealtimeLineageEvent.class));
    }

    @Test
    @DisplayName("空队列时 processPendingEvents 应无操作")
    void processPendingEventsEmptyQueue() {
        service.simulateCdcEvent();
        // 消费一次
        when(lineageAnalysisPort.analyzeLineage(anyString())).thenReturn(null);
        service.processPendingEvents();

        // 第二次调用队列为空
        service.processPendingEvents();

        verify(realtimeLineagePort, times(1)).saveEvent(any(RealtimeLineageEvent.class));
    }

    @Test
    @DisplayName("getStats 应返回正确的统计信息")
    void getStats() {
        when(realtimeLineagePort.countTodayProcessed()).thenReturn(42);

        Map<String, Object> stats = service.getStats();

        assertEquals(0, stats.get("pendingQueueSize"));
        assertEquals(42, stats.get("todayProcessed"));
    }

    @Test
    @DisplayName("getSqlStream 应查询实时 SQL 流")
    void getSqlStream() {
        RealtimeLineageEvent mockEvent = new RealtimeLineageEvent();
        mockEvent.setEventId("1");
        mockEvent.setSource("test");
        when(realtimeLineagePort.getRecentSqlStream(1, 20)).thenReturn(List.of(mockEvent));

        List<RealtimeLineageEvent> stream = service.getSqlStream(1, 20);

        assertEquals(1, stream.size());
        assertEquals("test", stream.get(0).getSource());
    }

    @Test
    @DisplayName("RealtimeLineagePort 为 null 时 getSqlStream 应返回空列表")
    void getSqlStreamWithNullPort() {
        // 使用无 port 注入的 service —— 需要手动构造 null 场景
        RealtimeLineageService nullPortService = new RealtimeLineageService();

        List<RealtimeLineageEvent> stream = nullPortService.getSqlStream(1, 20);
        assertTrue(stream.isEmpty());

        Map<String, Object> stats = nullPortService.getStats();
        assertEquals(0, stats.get("todayProcessed"));
    }
}
