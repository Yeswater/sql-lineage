package com.wateryes.sqllineage.application.lineage;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.wateryes.sqllineage.application.ai.AiModelRouter;
import com.wateryes.sqllineage.application.ai.PromptRegistryService;
import com.wateryes.sqllineage.application.lineage.impact.ImpactAnalysisUseCase;
import com.wateryes.sqllineage.application.lineage.trace.TraceAnalysisUseCase;
import com.wateryes.sqllineage.domain.ai.model.AiScenarioEnum;
import com.wateryes.sqllineage.domain.ai.model.PromptKey;
import com.wateryes.sqllineage.domain.lineage.model.ImpactResult;
import com.wateryes.sqllineage.domain.lineage.model.LineageNarrativeDirectionEnum;
import com.wateryes.sqllineage.domain.lineage.model.TraceResult;
import com.wateryes.sqllineage.domain.shared.BizCode;
import com.wateryes.sqllineage.domain.shared.BusinessException;
import com.wateryes.sqllineage.infrastructure.ai.AiApiCallHelper;
import com.wateryes.sqllineage.interfaces.rest.dto.LineageNarrativeVO;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.ai.chat.client.ChatClient;
import org.springframework.stereotype.Service;

import java.util.ArrayList;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Set;
import java.util.stream.Collectors;

/**
 * 血缘影响/溯源叙事用例
 */
@Service
public class LineageNarrativeUseCase {

    private static final Logger log = LoggerFactory.getLogger(LineageNarrativeUseCase.class);

    private static final int MAX_NODES = 40;
    private static final int MAX_DEPTH = 5;

    private final ImpactAnalysisUseCase impactAnalysisUseCase;
    private final TraceAnalysisUseCase traceAnalysisUseCase;
    private final AiModelRouter aiModelRouter;
    private final PromptRegistryService promptRegistryService;
    private final AiApiCallHelper aiApiCallHelper;

    public LineageNarrativeUseCase(ImpactAnalysisUseCase impactAnalysisUseCase,
                                   TraceAnalysisUseCase traceAnalysisUseCase,
                                   AiModelRouter aiModelRouter,
                                   PromptRegistryService promptRegistryService,
                                   AiApiCallHelper aiApiCallHelper) {
        this.impactAnalysisUseCase = impactAnalysisUseCase;
        this.traceAnalysisUseCase = traceAnalysisUseCase;
        this.aiModelRouter = aiModelRouter;
        this.promptRegistryService = promptRegistryService;
        this.aiApiCallHelper = aiApiCallHelper;
    }

    /**
     * 生成血缘叙事报告
     *
     * @param tableName 表名
     * @param direction 方向 UP/DOWN
     * @param maxDepth  最大深度
     * @return 叙事 VO
     */
    public LineageNarrativeVO generate(String tableName, LineageNarrativeDirectionEnum direction, Integer maxDepth) {
        if (tableName == null || tableName.isBlank()) {
            throw new BusinessException(BizCode.BAD_REQUEST, "表名不能为空");
        }
        int depth = maxDepth != null && maxDepth > 0 ? Math.min(maxDepth, MAX_DEPTH) : MAX_DEPTH;
        LineageNarrativeDirectionEnum dir = direction != null ? direction : LineageNarrativeDirectionEnum.DOWN;

        Set<String> relatedTables = new LinkedHashSet<>();
        relatedTables.add(tableName);
        String graphSummary;
        boolean truncated = false;

        if (dir == LineageNarrativeDirectionEnum.DOWN) {
            ImpactResult impact = impactAnalysisUseCase.analyze(tableName, depth);
            impact.getDirectDownstream().forEach(t -> relatedTables.add(t.getTableName()));
            impact.getIndirectDownstream().forEach(t -> relatedTables.add(t.getTableName()));
            graphSummary = buildImpactSummary(impact);
            truncated = relatedTables.size() > MAX_NODES;
        } else {
            TraceResult trace = traceAnalysisUseCase.analyze(tableName, depth);
            trace.getDirectUpstream().forEach(t -> relatedTables.add(t.getTableName()));
            trace.getIndirectUpstream().forEach(t -> relatedTables.add(t.getTableName()));
            graphSummary = buildTraceSummary(trace);
            truncated = relatedTables.size() > MAX_NODES;
        }

        List<String> highlightNodes = relatedTables.stream()
                .filter(t -> !t.equals(tableName))
                .limit(MAX_NODES)
                .collect(Collectors.toList());

        String directionLabel = dir == LineageNarrativeDirectionEnum.DOWN ? "下游影响" : "上游溯源";
        String title = tableName + " · " + directionLabel + "报告";

        List<String> paragraphs = generateParagraphs(tableName, directionLabel, graphSummary, highlightNodes);
        if (truncated) {
            paragraphs.add("注：关联表数量较多，报告已截断展示前 " + MAX_NODES + " 个节点，完整清单请在图谱中查看。");
        }

        return LineageNarrativeVO.builder()
                .title(title)
                .paragraphs(paragraphs)
                .highlightNodes(highlightNodes)
                .truncated(truncated)
                .truncateHint(truncated ? "已截断至 " + MAX_NODES + " 个关联表" : null)
                .build();
    }

    private List<String> generateParagraphs(String tableName, String directionLabel,
                                            String graphSummary, List<String> highlightNodes) {
        ChatClient chatClient = aiModelRouter.getChatClient(AiScenarioEnum.CHAT);
        if (chatClient == null) {
            return buildRuleParagraphs(tableName, directionLabel, highlightNodes);
        }

        String userPrompt = """
                中心表：%s
                分析方向：%s
                结构化子图：
                %s
                关联表（%d 个）：%s

                请用 2-4 段中文叙事，说明业务影响或数据来源，提及关键表名。
                """.formatted(
                tableName,
                directionLabel,
                graphSummary,
                highlightNodes.size(),
                String.join(", ", highlightNodes.stream().limit(15).toList()));

        try {
            String response = aiApiCallHelper.executeWithRetry(
                    () -> chatClient.prompt()
                            .system(promptRegistryService.getPrompt(PromptKey.LINEAGE_NARRATIVE))
                            .user(userPrompt)
                            .call()
                            .content(),
                    "LineageNarrativeUseCase.generate",
                    userPrompt.length());

            return splitParagraphs(response);
        } catch (Exception e) {
            log.warn("血缘叙事 AI 调用失败: {}", e.getMessage());
            return buildRuleParagraphs(tableName, directionLabel, highlightNodes);
        }
    }

    private List<String> buildRuleParagraphs(String tableName, String directionLabel, List<String> nodes) {
        List<String> paragraphs = new ArrayList<>();
        paragraphs.add("针对表 **" + tableName + "** 的" + directionLabel + "分析，共发现 "
                + nodes.size() + " 张关联表。");
        if (!nodes.isEmpty()) {
            paragraphs.add("关键关联表包括：" + String.join("、", nodes.stream().limit(10).toList()) + "。");
        }
        paragraphs.add("建议在变更该表结构或逻辑前，确认上述下游/上游任务与报表的依赖关系。");
        return paragraphs;
    }

    private List<String> splitParagraphs(String text) {
        if (text == null || text.isBlank()) {
            return List.of("暂无叙事内容");
        }
        String[] parts = text.split("\n\n+");
        List<String> result = new ArrayList<>();
        for (String part : parts) {
            String trimmed = part.trim();
            if (!trimmed.isEmpty()) {
                result.add(trimmed);
            }
        }
        return result.isEmpty() ? List.of(text.trim()) : result;
    }

    private String buildImpactSummary(ImpactResult impact) {
        StringBuilder sb = new StringBuilder();
        sb.append("直接下游 ").append(impact.getDirectDownstream().size()).append(" 张：");
        impact.getDirectDownstream().stream().limit(10).forEach(t ->
                sb.append(t.getTableName()).append("(depth=").append(t.getDepth()).append(") "));
        sb.append("\n间接下游 ").append(impact.getIndirectDownstream().size()).append(" 张");
        return sb.toString();
    }

    private String buildTraceSummary(TraceResult trace) {
        StringBuilder sb = new StringBuilder();
        sb.append("直接上游 ").append(trace.getDirectUpstream().size()).append(" 张：");
        trace.getDirectUpstream().stream().limit(10).forEach(t ->
                sb.append(t.getTableName()).append("(depth=").append(t.getDepth()).append(") "));
        sb.append("\n间接上游 ").append(trace.getIndirectUpstream().size()).append(" 张");
        return sb.toString();
    }
}
