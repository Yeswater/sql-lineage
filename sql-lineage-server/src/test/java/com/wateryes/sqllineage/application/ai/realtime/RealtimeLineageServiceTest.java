package com.wateryes.sqllineage.application.ai.realtime;

import com.wateryes.sqllineage.domain.ai.model.RealtimeLineageEvent;
import com.wateryes.sqllineage.domain.ai.port.RealtimeLineagePort;
import com.wateryes.sqllineage.domain.lineage.model.SqlLineageResult;
import com.wateryes.sqllineage.application.lineage.ParserLineageAnalysisUseCase;
import com.wateryes.sqllineage.infrastructure.mq.RealtimeSqlMessage;
import com.wateryes.sqllineage.infrastructure.persistence.mapper.LineageRelationMapper;
import com.wateryes.sqllineage.infrastructure.persistence.mapper.LineageTableNodeMapper;
import com.wateryes.sqllineage.interfaces.rest.dto.RealtimeSqlStreamPageVO;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.time.LocalDateTime;
import java.util.List;
import java.util.Map;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.*;
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
@DisplayName("RealtimeLineageService 实时血缘追踪服务测试")
class RealtimeLineageServiceTest {

    @Mock
    private RealtimeLineagePort realtimeLineagePort;

    @Mock
    private ParserLineageAnalysisUseCase parserLineageAnalysisUseCase;

    @Mock
    private LineageTableNodeMapper tableNodeMapper;

    @Mock
    private LineageRelationMapper relationMapper;

    @InjectMocks
    private RealtimeLineageService service;

    @Test
    @DisplayName("handleRealtimeMessage 应分析 SQL 并持久化事件")
    void handleRealtimeMessage() {
        RealtimeSqlMessage message = RealtimeSqlMessage.builder()
                .eventId("evt-1")
                .source("test-pg")
                .sqlText("SELECT 1")
                .dialect("postgres")
                .captureTime(LocalDateTime.now())
                .build();

        SqlLineageResult result = SqlLineageResult.builder().analysisId(99L).build();
        when(parserLineageAnalysisUseCase.analyze("SELECT 1", "postgres")).thenReturn(result);

        service.handleRealtimeMessage(message);

        verify(realtimeLineagePort).saveEvent(argThat(e -> e.getAnalysisId() != null && e.getAnalysisId() == 99L));
        Map<String, Object> stats = service.getStats();
        assertEquals(0, stats.get("todayProcessed"));
    }

    @Test
    @DisplayName("getSqlStreamPage 应返回分页结果")
    void getSqlStreamPage() {
        RealtimeLineageEvent mockEvent = new RealtimeLineageEvent();
        mockEvent.setEventId("1");
        mockEvent.setSource("test");
        when(realtimeLineagePort.getRecentSqlStream(1, 20)).thenReturn(List.of(mockEvent));
        when(realtimeLineagePort.countSqlStream()).thenReturn(1L);

        RealtimeSqlStreamPageVO page = service.getSqlStreamPage(1, 20);

        assertEquals(1, page.getRecords().size());
        assertEquals(1L, page.getTotal());
    }

    @Test
    @DisplayName("RealtimeLineagePort 为 null 时 getSqlStreamPage 应返回空分页")
    void getSqlStreamPageWithNullPort() {
        RealtimeLineageService nullPortService = new RealtimeLineageService();

        RealtimeSqlStreamPageVO page = nullPortService.getSqlStreamPage(1, 20);
        assertTrue(page.getRecords().isEmpty());
        assertEquals(0, page.getTotal());
    }
}
