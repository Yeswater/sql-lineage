package com.wateryes.sqllineage.application.lineage;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.wateryes.sqllineage.application.ai.AiModelRouter;
import com.wateryes.sqllineage.application.ai.PromptRegistryService;
import com.wateryes.sqllineage.domain.ai.model.AiScenarioEnum;
import com.wateryes.sqllineage.domain.ai.model.PromptKey;
import com.wateryes.sqllineage.domain.shared.BizCode;
import com.wateryes.sqllineage.domain.shared.BusinessException;
import com.wateryes.sqllineage.infrastructure.ai.AiApiCallHelper;
import com.wateryes.sqllineage.infrastructure.persistence.entity.LineageAnalysisEntity;
import com.wateryes.sqllineage.infrastructure.persistence.entity.LineageRelationEntity;
import com.wateryes.sqllineage.infrastructure.persistence.mapper.LineageAnalysisMapper;
import com.wateryes.sqllineage.infrastructure.persistence.mapper.LineageRelationMapper;
import com.wateryes.sqllineage.interfaces.rest.dto.CompareInterpretVO;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.ai.chat.client.ChatClient;
import org.springframework.stereotype.Service;
import org.springframework.util.StringUtils;

import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.stream.Collectors;

/**
 * 双分析对比 AI 解读用例
 */
@Service
public class CompareInterpretUseCase {

    private static final Logger log = LoggerFactory.getLogger(CompareInterpretUseCase.class);

    private final LineageAnalysisMapper analysisMapper;
    private final LineageRelationMapper relationMapper;
    private final AiModelRouter aiModelRouter;
    private final PromptRegistryService promptRegistryService;
    private final AiApiCallHelper aiApiCallHelper;
    private final ObjectMapper objectMapper;

    public CompareInterpretUseCase(LineageAnalysisMapper analysisMapper,
                                   LineageRelationMapper relationMapper,
                                   AiModelRouter aiModelRouter,
                                   PromptRegistryService promptRegistryService,
                                   AiApiCallHelper aiApiCallHelper,
                                   ObjectMapper objectMapper) {
        this.analysisMapper = analysisMapper;
        this.relationMapper = relationMapper;
        this.aiModelRouter = aiModelRouter;
        this.promptRegistryService = promptRegistryService;
        this.aiApiCallHelper = aiApiCallHelper;
        this.objectMapper = objectMapper;
    }

    /**
     * 对比两次分析并生成 AI 解读
     *
     * @param leftAnalysisId  左侧分析 ID
     * @param rightAnalysisId 右侧分析 ID
     * @return 解读 VO
     */
    public CompareInterpretVO interpret(Long leftAnalysisId, Long rightAnalysisId) {
        verifyAnalysis(leftAnalysisId);
        verifyAnalysis(rightAnalysisId);

        Set<String> leftEdges = loadEdgeKeys(leftAnalysisId);
        Set<String> rightEdges = loadEdgeKeys(rightAnalysisId);

        Set<String> addedKeys = new HashSet<>(rightEdges);
        addedKeys.removeAll(leftEdges);
        Set<String> removedKeys = new HashSet<>(leftEdges);
        removedKeys.removeAll(rightEdges);

        List<String> added = addedKeys.stream().sorted().limit(50).collect(Collectors.toList());
        List<String> removed = removedKeys.stream().sorted().limit(50).collect(Collectors.toList());

        CompareInterpretVO ruleBased = CompareInterpretVO.builder()
                .summary(buildRuleSummary(added.size(), removed.size()))
                .added(added)
                .removed(removed)
                .riskNotes(buildRiskNotes(added, removed))
                .build();

        ChatClient chatClient = aiModelRouter.getChatClient(AiScenarioEnum.CHAT);
        if (chatClient == null) {
            return ruleBased;
        }

        String userPrompt = """
                左分析 ID=%d，边数=%d
                右分析 ID=%d，边数=%d
                新增边（%d）：
                %s
                删除边（%d）：
                %s

                请输出 JSON：
                {
                  "summary": "总体摘要",
                  "added": ["新增说明"],
                  "removed": ["删除说明"],
                  "riskNotes": ["风险说明"]
                }
                """.formatted(
                leftAnalysisId, leftEdges.size(),
                rightAnalysisId, rightEdges.size(),
                added.size(), String.join("\n", added.stream().limit(20).toList()),
                removed.size(), String.join("\n", removed.stream().limit(20).toList()));

        try {
            String response = aiApiCallHelper.executeWithRetry(
                    () -> chatClient.prompt()
                            .system(promptRegistryService.getPrompt(PromptKey.COMPARE_INTERPRET))
                            .user(userPrompt)
                            .call()
                            .content(),
                    "CompareInterpretUseCase.interpret",
                    userPrompt.length());

            return mergeWithStructured(response, added, removed);
        } catch (Exception e) {
            log.warn("对比解读 AI 调用失败: {}", e.getMessage());
            return ruleBased;
        }
    }

    private CompareInterpretVO mergeWithStructured(String response, List<String> added, List<String> removed) {
        try {
            String json = extractJson(response);
            @SuppressWarnings("unchecked")
            Map<String, Object> parsed = objectMapper.readValue(json, Map.class);
            return CompareInterpretVO.builder()
                    .summary(parsed.get("summary") != null ? parsed.get("summary").toString()
                            : buildRuleSummary(added.size(), removed.size()))
                    .added(!added.isEmpty() ? added : toStringList(parsed.get("added")))
                    .removed(!removed.isEmpty() ? removed : toStringList(parsed.get("removed")))
                    .riskNotes(toStringList(parsed.get("riskNotes")))
                    .build();
        } catch (Exception e) {
            log.warn("解析对比解读 JSON 失败: {}", e.getMessage());
            return CompareInterpretVO.builder()
                    .summary(buildRuleSummary(added.size(), removed.size()))
                    .added(added)
                    .removed(removed)
                    .riskNotes(buildRiskNotes(added, removed))
                    .build();
        }
    }

    private void verifyAnalysis(Long analysisId) {
        LineageAnalysisEntity entity = analysisMapper.selectById(analysisId);
        if (entity == null) {
            throw new BusinessException(BizCode.NOT_FOUND, "分析记录不存在: " + analysisId);
        }
    }

    private Set<String> loadEdgeKeys(Long analysisId) {
        List<LineageRelationEntity> relations = relationMapper.selectList(
                new LambdaQueryWrapper<LineageRelationEntity>()
                        .eq(LineageRelationEntity::getAnalysisId, analysisId));
        Set<String> keys = new HashSet<>();
        for (LineageRelationEntity rel : relations) {
            keys.add(formatEdge(rel));
        }
        return keys;
    }

    private String formatEdge(LineageRelationEntity rel) {
        return String.format("%s.%s -> %s.%s [%s]",
                nullToEmpty(rel.getSourceTable()),
                nullToEmpty(rel.getSourceColumn()),
                nullToEmpty(rel.getTargetTable()),
                nullToEmpty(rel.getTargetColumn()),
                nullToEmpty(rel.getRelationType()));
    }

    private String nullToEmpty(String value) {
        return value != null ? value : "";
    }

    private String buildRuleSummary(int addedCount, int removedCount) {
        if (addedCount == 0 && removedCount == 0) {
            return "两次分析的血缘边完全一致，无差异。";
        }
        return String.format("两次分析差异：新增 %d 条血缘边，删除 %d 条血缘边。", addedCount, removedCount);
    }

    private List<String> buildRiskNotes(List<String> added, List<String> removed) {
        List<String> notes = new ArrayList<>();
        if (!added.isEmpty()) {
            notes.add("新增边可能来自 AI 补全或 SQL 变更，建议抽样核对源 SQL。");
        }
        if (!removed.isEmpty()) {
            notes.add("删除边可能因解析器升级或 AI 漏报，建议对比原始 SQL 确认。");
        }
        if (notes.isEmpty()) {
            notes.add("无显著风险，两次结果一致。");
        }
        return notes;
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
