package com.wateryes.sqllineage.infrastructure.ai.adapter;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.wateryes.sqllineage.domain.ai.port.AutoFixPort;
import com.wateryes.sqllineage.domain.ai.model.AutoFixProposal;
import com.wateryes.sqllineage.application.ai.PromptRegistryService;
import com.wateryes.sqllineage.domain.ai.model.PromptKey;
import com.wateryes.sqllineage.domain.shared.BusinessException;
import com.wateryes.sqllineage.infrastructure.ai.AiApiCallHelper;
import com.wateryes.sqllineage.infrastructure.ai.AiUpstreamError;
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
 * AI 自动修复适配器——调用 DeepSeek 模型分析 CONFLICT 并生成修复建议
 *
 * @author wateryes
 */
@Component
public class AutoFixAdapter implements AutoFixPort {

    private static final Logger log = LoggerFactory.getLogger(AutoFixAdapter.class);

    @Autowired
    private AiModelRouter aiModelRouter;

    @Autowired
    private AiApiCallHelper aiApiCallHelper;

    @Autowired
    private PromptRegistryService promptRegistryService;

    private final ObjectMapper objectMapper = new ObjectMapper();

    private static final String USER_TEMPLATE = """
            SQL 语句：
            ```
            %s
            ```

            传统引擎解析结果：
            %s

            AI 分析结果：
            %s

            请输出 JSON（只输出 JSON，不要多余文字）：
            {
              "rootCause": "根因分析",
              "confidence": 85,
              "proposedRelations": [
                {"sourceTable": "...", "sourceColumn": "...", "targetTable": "...", "targetColumn": "...", "relationType": "select"}
              ]
            }

            要求：
            1. rootCause 说明为什么传统引擎和 AI 的结果不同
            2. proposedRelations 是 AI 建议应该添加的关系（AI 发现了但传统引擎遗漏的）
            3. confidence 是 0-100 的整数，表示修复建议的置信度
            """;

    @Override
    public AutoFixProposal analyzeConflict(Long conflictAnalysisId, String originalSql,
                                            String parserResultJson, String aiResultJson) {
        ChatClient chatClient = aiModelRouter.getChatClient(AiScenarioEnum.AUTO_FIX);
        if (chatClient == null) {
            log.warn("ChatClient 未注入，返回空修复建议");
            AutoFixProposal fallback = new AutoFixProposal();
            fallback.setConflictAnalysisId(conflictAnalysisId);
            fallback.setOriginalSql(originalSql);
            fallback.setRootCause("AI 服务未启用");
            fallback.setConfidence(0);
            fallback.setAiCallSuccess(false);
            return fallback;
        }

        String prompt = USER_TEMPLATE.formatted(originalSql, parserResultJson, aiResultJson);
        String systemPrompt = promptRegistryService.getPrompt(PromptKey.AUTO_FIX);

        try {
            String response = aiApiCallHelper.executeWithRetry(
                    () -> chatClient.prompt()
                            .system(systemPrompt)
                            .user(prompt)
                            .call()
                            .content(),
                    "AutoFixAdapter.analyzeConflict",
                    prompt.length());

            @SuppressWarnings("unchecked")
            Map<String, Object> parsed = objectMapper.readValue(response, Map.class);

            AutoFixProposal proposal = new AutoFixProposal();
            proposal.setConflictAnalysisId(conflictAnalysisId);
            proposal.setOriginalSql(originalSql);
            proposal.setRootCause(parsed.getOrDefault("rootCause", "").toString());
            proposal.setConfidence(Double.parseDouble(parsed.getOrDefault("confidence", "0").toString()));
            proposal.setAiCallSuccess(true);

            @SuppressWarnings("unchecked")
            List<Map<String, Object>> rels = (List<Map<String, Object>>) parsed.getOrDefault("proposedRelations", new ArrayList<>());
            List<AutoFixProposal.ProposedRelation> relations = new ArrayList<>();
            for (Map<String, Object> r : rels) {
                relations.add(new AutoFixProposal.ProposedRelation(
                        r.getOrDefault("sourceTable", "").toString(),
                        r.getOrDefault("sourceColumn", "").toString(),
                        r.getOrDefault("targetTable", "").toString(),
                        r.getOrDefault("targetColumn", "").toString(),
                        r.getOrDefault("relationType", "select").toString()
                ));
            }
            proposal.setProposedRelations(relations);

            return proposal;
        } catch (BusinessException e) {
            log.error("AI 自动修复分析失败: {}", e.getMessage());
            return buildFailureProposal(conflictAnalysisId, originalSql, e.getMessage());
        } catch (Exception e) {
            log.error("AI 自动修复分析失败: {}", e.getMessage());
            return buildFailureProposal(conflictAnalysisId, originalSql, "AI 分析异常: " + e.getMessage());
        }
    }

    private AutoFixProposal buildFailureProposal(Long conflictAnalysisId, String originalSql, String rootCause) {
        AutoFixProposal fallback = new AutoFixProposal();
        fallback.setConflictAnalysisId(conflictAnalysisId);
        fallback.setOriginalSql(originalSql);
        fallback.setRootCause(rootCause);
        fallback.setConfidence(0);
        fallback.setAiCallSuccess(false);
        AiUpstreamError upstream = aiApiCallHelper.getLastUpstreamError();
        if (upstream != null) {
            fallback.setUpstreamHttpStatus(upstream.httpStatus());
            fallback.setUpstreamErrorBody(upstream.responseBody());
        }
        return fallback;
    }
}
