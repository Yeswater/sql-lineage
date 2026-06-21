package com.wateryes.sqllineage.infrastructure.ai.adapter;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.wateryes.sqllineage.application.ai.PromptRegistryService;
import com.wateryes.sqllineage.domain.ai.model.PromptKey;
import com.wateryes.sqllineage.domain.ai.model.SchemaSuggestion;
import com.wateryes.sqllineage.domain.ai.port.AiSuggestionPort;
import com.wateryes.sqllineage.infrastructure.ai.AiApiCallHelper;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import com.wateryes.sqllineage.application.ai.AiModelRouter;
import com.wateryes.sqllineage.domain.ai.model.AiScenarioEnum;
import org.springframework.ai.chat.client.ChatClient;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Component;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;

/**
 * AI 智能建模适配器——调用 DeepSeek 模型推断未知表 schema
 *
 * @author wateryes
 */
@Component
public class AiSuggestionAdapter implements AiSuggestionPort {

    private static final Logger log = LoggerFactory.getLogger(AiSuggestionAdapter.class);

    @Autowired
    private AiModelRouter aiModelRouter;

    @Autowired
    private AiApiCallHelper aiApiCallHelper;

    @Autowired
    private PromptRegistryService promptRegistryService;

    private final ObjectMapper objectMapper = new ObjectMapper();

    private static final String USER_TEMPLATE = """
            基于以下上下文，推断表 `%s` 的列结构。

            SQL 上下文：
            ```
            %s
            ```

            已知相关表的 schema：
            %s

            %s

            请输出 JSON 格式的 schema 建议（只输出 JSON，不要其他文字）：
            {
              "inferredPurpose": "表用途说明",
              "columns": [
                {"columnName": "列名", "inferredType": "类型", "isPrimaryKey": false, "foreignKeyRef": null}
              ]
            }

            要求：
            1. 根据 SQL 中该表的使用方式推断列名和类型
            2. 如果 SQL 中使用 SELECT * 或 INSERT 语句，参考已知表的 schema
            3. 主键名为 id，类型 BIGINT
            4. 外键用 foreignKeyRef 表示，格式为 "表名.列名"
            """;

    @Override
    public SchemaSuggestion suggestSchema(String tableName, String sqlContext,
                                          String knownSchemaJson, String ragSection) {
        ChatClient chatClient = aiModelRouter.getChatClient(AiScenarioEnum.SCHEMA_SUGGEST);
        if (chatClient == null) {
            log.warn("ChatClient 未注入，返回默认 schema 建议");
            return new SchemaSuggestion(tableName, "AI 服务未启用，无法推断",
                    List.of(new SchemaSuggestion.SuggestedColumn("id", "BIGINT", true, null)));
        }

        String ragText = ragSection != null && !ragSection.isBlank() ? ragSection : "";
        String prompt = USER_TEMPLATE.formatted(tableName, sqlContext,
                knownSchemaJson != null ? knownSchemaJson : "无已知 schema", ragText);
        String systemPrompt = promptRegistryService.getPrompt(PromptKey.SCHEMA_SUGGEST);

        try {
            String response = aiApiCallHelper.executeWithRetry(
                    () -> chatClient.prompt()
                            .system(systemPrompt)
                            .user(prompt)
                            .call()
                            .content(),
                    "AiSuggestionAdapter.suggestSchema",
                    prompt.length());

            @SuppressWarnings("unchecked")
            Map<String, Object> parsed = objectMapper.readValue(response, Map.class);

            String purpose = parsed.getOrDefault("inferredPurpose", "").toString();

            @SuppressWarnings("unchecked")
            List<Map<String, Object>> cols = (List<Map<String, Object>>) parsed.getOrDefault("columns", new ArrayList<>());
            List<SchemaSuggestion.SuggestedColumn> columns = new ArrayList<>();
            for (Map<String, Object> col : cols) {
                columns.add(new SchemaSuggestion.SuggestedColumn(
                        col.getOrDefault("columnName", "").toString(),
                        col.getOrDefault("inferredType", "VARCHAR(255)").toString(),
                        Boolean.TRUE.equals(col.get("isPrimaryKey")),
                        col.get("foreignKeyRef") != null ? col.get("foreignKeyRef").toString() : null
                ));
            }

            return new SchemaSuggestion(tableName, purpose, columns);
        } catch (Exception e) {
            log.error("AI schema 建议失败: {}", e.getMessage());
            return new SchemaSuggestion(tableName, "AI 推断失败: " + e.getMessage(),
                    List.of(new SchemaSuggestion.SuggestedColumn("id", "BIGINT", true, null)));
        }
    }
}
