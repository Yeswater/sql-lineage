package com.wateryes.sqllineage.application.lineage.graph.nodes;

import com.wateryes.sqllineage.application.lineage.AnalysisFlowNodeService;
import com.wateryes.sqllineage.application.lineage.graph.AnalysisState;
import com.wateryes.sqllineage.domain.shared.BizCode;
import com.wateryes.sqllineage.domain.shared.BusinessException;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.ai.chat.client.ChatClient;
import org.springframework.ai.chat.messages.SystemMessage;
import org.springframework.ai.chat.messages.UserMessage;
import org.springframework.ai.chat.model.ChatModel;
import org.springframework.ai.chat.prompt.Prompt;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Component;

import java.util.HashMap;
import java.util.List;
import java.util.Map;

/**
 * 节点 5：AI 血缘分析
 * <p>
 * 调用 AI 大模型（DeepSeek V4），传入原始 SQL 和上下文提示词，
 * 获取结构化 JSON 格式的血缘分析结果。
 * <p>
 * 不内置自动重试，超时或错误由页面手动重试。
 *
 * @author wateryes
 */
@Component
public class AiAnalyzeNode extends AbstractGraphNode {

    private static final Logger log = LoggerFactory.getLogger(AiAnalyzeNode.class);

    private final ChatModel chatModel;

    private final ChatClient chatClient;

    private static final String SYSTEM_PROMPT = """
            你是一个专业的 SQL 血缘分析专家。请分析用户提供的 SQL 语句，输出结构化 JSON，
            字段说明：
            - sqlType: SQL 类型，DDL/DML/DQL
            - summary: 血缘分析摘要
            - sourceTables: 源表列表，每个元素包含 tableName(表名), alias(别名), type(类型: table/view/cte/subquery), columns(涉及的列名列表)
            - targetTables: 目标表列表，结构与 sourceTables 一致
            - relations: 字段级关系列表，每个元素包含 sourceTable(源表), sourceColumn(源列), targetTable(目标表), targetColumn(目标列), relationType(关系类型: select/join/where/insert/update/delete/expression)

            只输出 JSON，不要包含任何其他文字。
            """;

    private static final String USER_PROMPT_TEMPLATE = """
            SQL 语句：
            ```
            %s
            ```
            %s
            请分析上述 SQL 的数据血缘关系。
            """;

    @Autowired
    public AiAnalyzeNode(AnalysisFlowNodeService flowNodeService,
                         ChatModel chatModel,
                         ChatClient chatClient) {
        super("ai_analyze", "AI 血缘分析", flowNodeService, 5);
        this.chatModel = chatModel;
        this.chatClient = chatClient;
    }

    @Override
    protected Map<String, Object> processNode(AnalysisState state) {
        Map<String, Object> updates = new HashMap<>();

        String sqlText = state.getSqlText();
        String contextPrompt = state.getContextPrompt();

        if (sqlText == null || sqlText.isBlank()) {
            throw new BusinessException(BizCode.SQL_EMPTY, "SQL 内容为空");
        }

        // 直接调用 AI（不重试，超时或错误由页面手动重试）
        String response = callAi(sqlText, contextPrompt != null ? contextPrompt : "");
        updates.put("aiResponse", response);

        return updates;
    }

    /**
     * 调用 AI
     */
    private String callAi(String sqlText, String contextPrompt) {
        String userPrompt = USER_PROMPT_TEMPLATE.formatted(sqlText, contextPrompt);

        if (chatClient != null) {
            return chatClient.prompt()
                    .system(SYSTEM_PROMPT)
                    .user(userPrompt)
                    .call()
                    .content();
        }

        if (chatModel != null) {
            Prompt prompt = new Prompt(List.of(
                    new SystemMessage(SYSTEM_PROMPT),
                    new UserMessage(userPrompt)
            ));
            var response = chatModel.call(prompt);
            return response.getResult().getOutput().getText();
        }

        throw new BusinessException(BizCode.SERVICE_UNAVAILABLE, "AI 模型未配置，请检查 spring.ai 配置");
    }

    @Override
    protected String buildOutputSummary(Map<String, Object> result) {
        String resp = (String) result.get("aiResponse");
        return "AI 响应字符数: " + (resp != null ? resp.length() : 0);
    }
}
