package com.wateryes.sqllineage.application.lineage.graph.nodes;

import com.wateryes.sqllineage.application.lineage.AnalysisFlowNodeService;
import com.wateryes.sqllineage.application.lineage.FlowNodeLogHelper;
import com.wateryes.sqllineage.application.lineage.graph.AnalysisState;
import com.wateryes.sqllineage.application.lineage.graph.LineageStateGraph;
import com.wateryes.sqllineage.domain.shared.BizCode;
import com.wateryes.sqllineage.domain.shared.BusinessException;
import com.wateryes.sqllineage.infrastructure.ai.AiApiCallHelper;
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
 * 单 API Key 限流时 AI 调用失败且已有解析器结果时，降级为 parser-only 继续融合。
 */
@Component
public class AiAnalyzeNode extends AbstractGraphNode {

    private static final Logger log = LoggerFactory.getLogger(AiAnalyzeNode.class);

    /** 发送给 AI 的 SQL 文本最大长度（字符数），超出部分截断 */
    private static final int MAX_INPUT_SQL_LENGTH = 20000;

    private final ChatModel chatModel;

    private final ChatClient chatClient;

    private final AiApiCallHelper aiApiCallHelper;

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
                         ChatClient chatClient,
                         AiApiCallHelper aiApiCallHelper) {
        super("ai_analyze", "AI 血缘分析", flowNodeService, 6);
        this.chatModel = chatModel;
        this.chatClient = chatClient;
        this.aiApiCallHelper = aiApiCallHelper;
    }

    @Override
    protected Map<String, Object> processNode(AnalysisState state) {
        Map<String, Object> updates = new HashMap<>();

        String sqlText = state.getSqlText();
        String contextPrompt = state.getContextPrompt();

        if (sqlText == null || sqlText.isBlank()) {
            throw new BusinessException(BizCode.SQL_EMPTY, "SQL 内容为空");
        }

        String sqlForAi = sqlText;
        if (sqlText.length() > MAX_INPUT_SQL_LENGTH) {
            sqlForAi = sqlText.substring(0, MAX_INPUT_SQL_LENGTH)
                    + "\n\n-- [以下省略 " + (sqlText.length() - MAX_INPUT_SQL_LENGTH) + " 字符]";
            log.warn("[Graph] SQL 文本过长 ({} 字符)，截断至 {} 字符后发送给 AI",
                    sqlText.length(), MAX_INPUT_SQL_LENGTH);
        }

        try {
            String response = callAi(sqlForAi, contextPrompt != null ? contextPrompt : "");
            updates.put("aiResponse", response);
        } catch (BusinessException e) {
            if (state.getParserResult() != null) {
                log.warn("[Graph] AI 调用失败，降级为解析器结果: {}", e.getMessage());
                updates.put(LineageStateGraph.KEY_SKIP_AI, true);
                return updates;
            }
            throw e;
        }

        return updates;
    }

    /**
     * 调用 AI（全局并发控制，失败不重试）
     */
    private String callAi(String sqlText, String contextPrompt) {
        String userPrompt = USER_PROMPT_TEMPLATE.formatted(sqlText, contextPrompt);
        int promptLen = userPrompt.length();

        return aiApiCallHelper.executeWithRetry(() -> {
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
        }, "AiAnalyzeNode", promptLen);
    }

    @Override
    protected String buildOutputSummary(Map<String, Object> result) {
        if (Boolean.TRUE.equals(result.get(LineageStateGraph.KEY_SKIP_AI))) {
            return buildOutputLog(Map.of(
                    "degraded", true,
                    "message", "AI 调用失败，已降级为仅使用解析器结果继续融合"));
        }
        String resp = (String) result.get("aiResponse");
        return buildOutputLog(FlowNodeLogHelper.aiInvokeSummaryOutput(resp));
    }
}
