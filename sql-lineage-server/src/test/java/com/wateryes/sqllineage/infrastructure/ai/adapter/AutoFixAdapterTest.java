package com.wateryes.sqllineage.infrastructure.ai.adapter;

import com.wateryes.sqllineage.domain.ai.model.AutoFixProposal;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import com.wateryes.sqllineage.application.ai.AiModelRouter;
import com.wateryes.sqllineage.domain.ai.model.AiScenarioEnum;

import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.when;

import static org.junit.jupiter.api.Assertions.*;

@ExtendWith(MockitoExtension.class)
@DisplayName("AutoFixAdapter AI 自动修复适配器测试")
class AutoFixAdapterTest {

    @InjectMocks
    private AutoFixAdapter adapter;

    @Mock
    private AiModelRouter aiModelRouter;

    @Test
    @DisplayName("ChatClient 未注入时返回默认回退修复建议")
    void analyzeConflictWithNoChatClient() {
        when(aiModelRouter.getChatClient(any(AiScenarioEnum.class))).thenReturn(null);
        AutoFixProposal result = adapter.analyzeConflict(
                1L, "SELECT * FROM t1", "{}", "{}");

        assertNotNull(result);
        assertEquals(1L, result.getConflictAnalysisId());
        assertEquals("AI 服务未启用", result.getRootCause());
        assertEquals(0.0, result.getConfidence());
    }
}
