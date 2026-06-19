package com.wateryes.sqllineage.ai.infrastructure.adapter;

import com.wateryes.sqllineage.ai.domain.model.AutoFixProposal;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.junit.jupiter.MockitoExtension;

import static org.junit.jupiter.api.Assertions.*;

/**
 * AutoFixAdapter 单元测试
 * <p>
 * 覆盖：ChatClient 未注入时的回退行为
 */
@ExtendWith(MockitoExtension.class)
@DisplayName("AutoFixAdapter AI 自动修复适配器测试")
class AutoFixAdapterTest {

    @InjectMocks
    private AutoFixAdapter adapter;

    @Test
    @DisplayName("ChatClient 未注入时返回默认回退修复建议")
    void analyzeConflictWithNoChatClient() {
        AutoFixProposal result = adapter.analyzeConflict(
                1L, "SELECT * FROM t1", "{}", "{}");

        assertNotNull(result);
        assertEquals(1L, result.getConflictAnalysisId());
        assertEquals("AI 服务未启用", result.getRootCause());
        assertEquals(0.0, result.getConfidence());
    }
}
