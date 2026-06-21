package com.wateryes.sqllineage.infrastructure.ai.adapter;

import com.wateryes.sqllineage.domain.ai.model.SchemaSuggestion;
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
@DisplayName("AiSuggestionAdapter AI 建模适配器测试")
class AiSuggestionAdapterTest {

    @InjectMocks
    private AiSuggestionAdapter adapter;

    @Mock
    private AiModelRouter aiModelRouter;

    @Test
    @DisplayName("ChatClient 未注入时返回默认兜底 schema")
    void suggestSchemaWithNoChatClient() {
        when(aiModelRouter.getChatClient(any(AiScenarioEnum.class))).thenReturn(null);
        SchemaSuggestion result = adapter.suggestSchema("staging_orders",
                "SELECT * FROM staging_orders", "{\"tables\":[]}", "");

        assertNotNull(result);
        assertEquals("staging_orders", result.getTableName());
        assertTrue(result.getInferredPurpose().contains("AI 服务未启用"));
        assertEquals(1, result.getColumns().size());
        assertEquals("id", result.getColumns().get(0).getColumnName());
        assertEquals("BIGINT", result.getColumns().get(0).getInferredType());
        assertTrue(result.getColumns().get(0).isPrimaryKey());
    }
}
