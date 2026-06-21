package com.wateryes.sqllineage.application.lineage.graph.nodes;

import com.wateryes.sqllineage.application.ai.PromptRegistryService;
import com.wateryes.sqllineage.application.lineage.AnalysisFlowNodeService;
import com.wateryes.sqllineage.application.lineage.FlowNodeLogHelper;
import com.wateryes.sqllineage.application.lineage.graph.AnalysisState;
import com.wateryes.sqllineage.application.lineage.graph.LineageStateGraph;
import com.wateryes.sqllineage.application.system.SystemConfigUseCase;
import com.wateryes.sqllineage.domain.ai.model.PromptKey;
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

    private final ChatModel chatModel;

    private final ChatClient chatClient;

    private final AiApiCallHelper aiApiCallHelper;

    private final PromptRegistryService promptRegistryService;

    private final SystemConfigUseCase systemConfigUseCase;

    private static final String USER_PROMPT_TEMPLATE = """
            SQL 语句：
            ```
            %s
            ```
            %s
            请分析上述 SQL 的数据血缘关系。
            """;

    public AiAnalyzeNode(AnalysisFlowNodeService flowNodeService,
                         ChatModel chatModel,
                         ChatClient chatClient,
                         AiApiCallHelper aiApiCallHelper,
                         PromptRegistryService promptRegistryService,
                         SystemConfigUseCase systemConfigUseCase) {
        super("ai_analyze", "AI 血缘分析", flowNodeService, 6);
        this.chatModel = chatModel;
        this.chatClient = chatClient;
        this.aiApiCallHelper = aiApiCallHelper;
        this.promptRegistryService = promptRegistryService;
        this.systemConfigUseCase = systemConfigUseCase;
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
        int maxInputSqlLength = systemConfigUseCase.getAiMaxInputSqlLength();
        if (sqlText.length() > maxInputSqlLength) {
            sqlForAi = sqlText.substring(0, maxInputSqlLength)
                    + "\n\n-- [以下省略 " + (sqlText.length() - maxInputSqlLength) + " 字符]";
            log.warn("[Graph] SQL 文本过长 ({} 字符)，截断至 {} 字符后发送给 AI",
                    sqlText.length(), maxInputSqlLength);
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
        String systemPrompt = promptRegistryService.getPrompt(PromptKey.AI_ANALYZE);
        String userPrompt = USER_PROMPT_TEMPLATE.formatted(sqlText, contextPrompt);
        int promptLen = userPrompt.length();

        return aiApiCallHelper.executeWithRetry(() -> {
            if (chatClient != null) {
                return chatClient.prompt()
                        .system(systemPrompt)
                        .user(userPrompt)
                        .call()
                        .content();
            }
            if (chatModel != null) {
                Prompt prompt = new Prompt(List.of(
                        new SystemMessage(systemPrompt),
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
        Map<String, Object> output = FlowNodeLogHelper.aiInvokeSummaryOutput(resp);
        output.put("agentView", FlowNodeLogHelper.buildAgentView("AI 分析 Agent",
                resp != null ? "AI 响应 " + resp.length() + " 字符" : "无响应",
                0, List.of("Prompt 版本 " + promptRegistryService.getVersion(PromptKey.AI_ANALYZE))));
        return buildOutputLog(output);
    }
}
