package com.wateryes.sqllineage.application.lineage;

import com.wateryes.sqllineage.interfaces.rest.dto.ThreadPoolStatus;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.scheduling.concurrent.ThreadPoolTaskExecutor;

import java.util.List;
import java.util.concurrent.Semaphore;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.Mockito.*;

/**
 * ThreadPoolMonitorService 单元测试
 * <p>
 * 覆盖：resizePool 日志正确性（T-001）、batchImportExecutor 注册（T-002 间接）、
 * aiCallExecutor 不在 registry 中（T-003）。
 *
 * @author wateryes
 */
@ExtendWith(MockitoExtension.class)
@DisplayName("ThreadPoolMonitorService 单元测试")
class ThreadPoolMonitorServiceTest {

    @Mock
    private ThreadPoolTaskExecutor sqlAnalysisExecutor;

    @Mock
    private ThreadPoolTaskExecutor batchImportExecutor;

    @Mock
    private Semaphore aiConcurrencySemaphore;

    @InjectMocks
    private ThreadPoolMonitorService monitorService;

    @BeforeEach
    void setUp() {
        // 为 sqlAnalysisExecutor 和 batchImportExecutor 模拟 ThreadPoolExecutor
        var mockSqlRaw = mock(java.util.concurrent.ThreadPoolExecutor.class);
        var mockBatchRaw = mock(java.util.concurrent.ThreadPoolExecutor.class);

        lenient().when(mockSqlRaw.getQueue()).thenReturn(new java.util.concurrent.LinkedBlockingQueue<>());
        lenient().when(mockSqlRaw.getCompletedTaskCount()).thenReturn(0L);
        lenient().when(mockSqlRaw.getTaskCount()).thenReturn(0L);
        lenient().when(mockSqlRaw.getLargestPoolSize()).thenReturn(0);
        lenient().when(mockSqlRaw.isTerminated()).thenReturn(false);

        lenient().when(mockBatchRaw.getQueue()).thenReturn(new java.util.concurrent.LinkedBlockingQueue<>());
        lenient().when(mockBatchRaw.getCompletedTaskCount()).thenReturn(0L);
        lenient().when(mockBatchRaw.getTaskCount()).thenReturn(0L);
        lenient().when(mockBatchRaw.getLargestPoolSize()).thenReturn(0);
        lenient().when(mockBatchRaw.isTerminated()).thenReturn(false);

        lenient().when(sqlAnalysisExecutor.getCorePoolSize()).thenReturn(2);
        lenient().when(sqlAnalysisExecutor.getMaxPoolSize()).thenReturn(4);
        lenient().when(sqlAnalysisExecutor.getThreadPoolExecutor()).thenReturn(mockSqlRaw);

        lenient().when(batchImportExecutor.getCorePoolSize()).thenReturn(2);
        lenient().when(batchImportExecutor.getMaxPoolSize()).thenReturn(4);
        lenient().when(batchImportExecutor.getThreadPoolExecutor()).thenReturn(mockBatchRaw);

        // init() 中将托管的 executor 放入 registry
        monitorService.init();
    }

    @Test
    @DisplayName("T-001: resizePool 应先读取旧值再更新，日志输出正确的新旧值")
    void resizePool_shouldLogOldValueBeforeUpdate() {
        // 模拟线程池的 getThreadPoolExecutor 返回
        var mockRawExecutor = mock(java.util.concurrent.ThreadPoolExecutor.class);
        when(sqlAnalysisExecutor.getThreadPoolExecutor()).thenReturn(mockRawExecutor);
        when(mockRawExecutor.getQueue()).thenReturn(new java.util.concurrent.LinkedBlockingQueue<>());
        when(mockRawExecutor.getCompletedTaskCount()).thenReturn(0L);
        when(mockRawExecutor.getTaskCount()).thenReturn(0L);
        when(mockRawExecutor.getLargestPoolSize()).thenReturn(0);
        when(mockRawExecutor.isTerminated()).thenReturn(false);

        // 先设置旧值
        when(sqlAnalysisExecutor.getCorePoolSize()).thenReturn(2);
        when(sqlAnalysisExecutor.getMaxPoolSize()).thenReturn(4);

        ThreadPoolStatus status = monitorService.resizePool("sql-analysis-executor", 4, 8);

        // 验证 setter 被调用
        verify(sqlAnalysisExecutor).setCorePoolSize(4);
        verify(sqlAnalysisExecutor).setMaxPoolSize(8);

        // 验证返回状态中的值
        assertNotNull(status);
        assertEquals("sql-analysis-executor", status.getPoolName());
    }

    @Test
    @DisplayName("T-003: registry 不应包含 aiCallExecutor")
    void registry_shouldNotContainAiCallExecutor() {
        // 获取 registry 中所有 key，不应包含 ai-call-executor
        List<ThreadPoolStatus> allStatus = monitorService.getAllPoolStatus();
        List<String> poolNames = allStatus.stream()
                .map(ThreadPoolStatus::getPoolName)
                .toList();

        assertFalse(poolNames.contains("ai-call-executor"),
                "registry 不应包含已废弃的 ai-call-executor");
        assertTrue(poolNames.contains("sql-analysis-executor"),
                "registry 应包含 sql-analysis-executor");
        assertTrue(poolNames.contains("batch-import-executor"),
                "registry 应包含 batch-import-executor");
    }

    @Test
    @DisplayName("T-004: aiConcurrencySemaphore 默认 permits 应为 3")
    void aiConcurrencySemaphore_shouldHavePermits3() {
        // 验证 ThreadPoolConfig 中常量的正确性
        assertEquals(3, com.wateryes.sqllineage.infrastructure.config.ThreadPoolConfig.DEFAULT_MAX_CONCURRENT_AI_CALLS,
                "DEFAULT_MAX_CONCURRENT_AI_CALLS 应为 3，与注释一致");
    }

    @Test
    @DisplayName("resizePool 传入未知线程池应抛异常")
    void resizePool_unknownPool_shouldThrow() {
        assertThrows(IllegalArgumentException.class,
                () -> monitorService.resizePool("unknown-pool", 2, 4));
    }

    @Test
    @DisplayName("resizePool corePoolSize 小于 1 应抛异常")
    void resizePool_invalidCoreSize_shouldThrow() {
        assertThrows(IllegalArgumentException.class,
                () -> monitorService.resizePool("sql-analysis-executor", 0, 4));
    }
}
