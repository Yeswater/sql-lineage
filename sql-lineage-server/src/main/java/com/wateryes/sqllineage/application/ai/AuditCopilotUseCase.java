package com.wateryes.sqllineage.application.ai;

import com.wateryes.sqllineage.application.ai.autofix.ConflictReviewSupport;
import com.wateryes.sqllineage.domain.ai.model.AiScenarioEnum;
import com.wateryes.sqllineage.domain.ai.model.AuditCopilotSuggestionEnum;
import com.wateryes.sqllineage.domain.ai.model.PromptKey;
import com.wateryes.sqllineage.domain.shared.BizCode;
import com.wateryes.sqllineage.domain.shared.BusinessException;
import com.wateryes.sqllineage.infrastructure.ai.AiApiCallHelper;
import com.wateryes.sqllineage.infrastructure.persistence.entity.LineageAnalysisEntity;
import com.wateryes.sqllineage.infrastructure.persistence.mapper.LineageAnalysisMapper;
import com.wateryes.sqllineage.interfaces.rest.dto.AuditCopilotVO;
import com.fasterxml.jackson.databind.ObjectMapper;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.ai.chat.client.ChatClient;
import org.springframework.stereotype.Service;
import org.springframework.util.StringUtils;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;

/**
 * 审核 Copilot 用例——为血缘审核页生成 AI 建议
 */
@Service
public class AuditCopilotUseCase {

    private static final Logger log = LoggerFactory.getLogger(AuditCopilotUseCase.class);

    private static final String USER_TEMPLATE = """
            分析记录 ID：%d
            原始 SQL：
            ```
            %s
            ```

            解析器关系数：%d
            AI 关系数：%d
            冲突明细：
            %s

            请输出 JSON（只输出 JSON）：
            {
              "conflictSummary": "冲突摘要",
              "suggestion": "APPROVE|REJECT|REVIEW",
              "reasons": ["理由1", "理由2"],
              "citations": ["引用字段说明"]
            }
            """;

    private final LineageAnalysisMapper analysisMapper;
    private final ConflictReviewSupport conflictReviewSupport;
    private final AiModelRouter aiModelRouter;
    private final PromptRegistryService promptRegistryService;
    private final AiApiCallHelper aiApiCallHelper;
    private final ObjectMapper objectMapper;

    public AuditCopilotUseCase(LineageAnalysisMapper analysisMapper,
                               ConflictReviewSupport conflictReviewSupport,
                               AiModelRouter aiModelRouter,
                               PromptRegistryService promptRegistryService,
                               AiApiCallHelper aiApiCallHelper,
                               ObjectMapper objectMapper) {
        this.analysisMapper = analysisMapper;
        this.conflictReviewSupport = conflictReviewSupport;
        this.aiModelRouter = aiModelRouter;
        this.promptRegistryService = promptRegistryService;
        this.aiApiCallHelper = aiApiCallHelper;
        this.objectMapper = objectMapper;
    }

    /**
     * 生成审核 Copilot 建议
     *
     * @param analysisId 分析记录 ID
     * @return Copilot 建议
     */
    public AuditCopilotVO generate(Long analysisId) {
        LineageAnalysisEntity analysis = analysisMapper.selectById(analysisId);
        if (analysis == null) {
            throw new BusinessException(BizCode.NOT_FOUND, "分析记录不存在");
        }

        ConflictReviewSupport.ConflictSnapshot snapshot = conflictReviewSupport.buildSnapshot(analysis);
        List<String> conflicts = snapshot.safeDetails();

        if (conflicts.isEmpty()) {
            return AuditCopilotVO.builder()
                    .conflictSummary("未发现 parser 与 AI 的冲突边")
                    .suggestion(AuditCopilotSuggestionEnum.APPROVE)
                    .reasons(List.of("解析器与 AI 结果一致，建议通过审核"))
                    .citations(List.of(
                            "parserCount=" + snapshot.parserRelationCount(),
                            "aiCount=" + snapshot.aiRelationCount()))
                    .build();
        }

        ChatClient chatClient = aiModelRouter.getChatClient(AiScenarioEnum.AUTO_FIX);
        if (chatClient == null) {
            return buildFallback(conflicts, snapshot);
        }

        String conflictText = String.join("\n", conflicts);
        String userPrompt = USER_TEMPLATE.formatted(
                analysisId,
                analysis.getOriginalSql() != null ? analysis.getOriginalSql() : "",
                snapshot.parserRelationCount(),
                snapshot.aiRelationCount(),
                conflictText);

        try {
            String response = aiApiCallHelper.executeWithRetry(
                    () -> chatClient.prompt()
                            .system(promptRegistryService.getPrompt(PromptKey.AUDIT_COPILOT))
                            .user(userPrompt)
                            .call()
                            .content(),
                    "AuditCopilotUseCase.generate",
                    userPrompt.length());

            return parseResponse(response, conflicts, snapshot);
        } catch (Exception e) {
            log.warn("审核 Copilot AI 调用失败: {}", e.getMessage());
            return buildFallback(conflicts, snapshot);
        }
    }

    private AuditCopilotVO parseResponse(String response,
                                         List<String> conflicts,
                                         ConflictReviewSupport.ConflictSnapshot snapshot) {
        try {
            String json = extractJson(response);
            @SuppressWarnings("unchecked")
            Map<String, Object> parsed = objectMapper.readValue(json, Map.class);
            AuditCopilotSuggestionEnum suggestion = AuditCopilotSuggestionEnum.fromCode(
                    parsed.get("suggestion") != null ? parsed.get("suggestion").toString() : "REVIEW");
            return AuditCopilotVO.builder()
                    .conflictSummary(parsed.get("conflictSummary") != null
                            ? parsed.get("conflictSummary").toString() : conflicts.get(0))
                    .suggestion(suggestion)
                    .reasons(toStringList(parsed.get("reasons")))
                    .citations(toStringList(parsed.get("citations")))
                    .build();
        } catch (Exception e) {
            log.warn("解析 Copilot JSON 失败: {}", e.getMessage());
            return buildFallback(conflicts, snapshot);
        }
    }

    private AuditCopilotVO buildFallback(List<String> conflicts,
                                         ConflictReviewSupport.ConflictSnapshot snapshot) {
        return AuditCopilotVO.builder()
                .conflictSummary("共 " + conflicts.size() + " 处冲突，首条：" + conflicts.get(0))
                .suggestion(AuditCopilotSuggestionEnum.REVIEW)
                .reasons(List.of("请人工对比 parser 与 AI 结果后裁决"))
                .citations(List.of(
                        "parserCount=" + snapshot.parserRelationCount(),
                        "aiCount=" + snapshot.aiRelationCount(),
                        "conflict_type=parser_vs_ai"))
                .build();
    }

    private List<String> toStringList(Object raw) {
        if (!(raw instanceof List<?> list)) {
            return List.of();
        }
        List<String> result = new ArrayList<>();
        for (Object item : list) {
            if (item != null) {
                result.add(item.toString());
            }
        }
        return result;
    }

    private String extractJson(String text) {
        if (!StringUtils.hasText(text)) {
            return "{}";
        }
        int start = text.indexOf('{');
        int end = text.lastIndexOf('}');
        if (start >= 0 && end > start) {
            return text.substring(start, end + 1);
        }
        return text.trim();
    }
}
