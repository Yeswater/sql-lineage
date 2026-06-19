package com.wateryes.sqllineage.ai.infrastructure.adapter;

import com.wateryes.sqllineage.ai.domain.model.SchemaSuggestion;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.junit.jupiter.MockitoExtension;

import static org.junit.jupiter.api.Assertions.*;

/**
 * AiSuggestionAdapter 单元测试
 * <p>
 * 覆盖：非 null 兜底逻辑（ChatClient 未注入时的回退行为）
 */
@ExtendWith(MockitoExtension.class)
@DisplayName("AiSuggestionAdapter AI 建模适配器测试")
class AiSuggestionAdapterTest {

    @InjectMocks
    private AiSuggestionAdapter adapter;

    @Test
    @DisplayName("ChatClient 未注入时返回默认兜底 schema")
    void suggestSchemaWithNoChatClient() {
        SchemaSuggestion result = adapter.suggestSchema("staging_orders",
                "SELECT * FROM staging_orders", "{\"tables\":[]}");

        assertNotNull(result);
        assertEquals("staging_orders", result.getTableName());
        assertTrue(result.getInferredPurpose().contains("AI 服务未启用"));
        assertEquals(1, result.getColumns().size());
        assertEquals("id", result.getColumns().get(0).getColumnName());
        assertEquals("BIGINT", result.getColumns().get(0).getInferredType());
        assertTrue(result.getColumns().get(0).isPrimaryKey());
    }
}
