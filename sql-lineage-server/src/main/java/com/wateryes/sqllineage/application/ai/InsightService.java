package com.wateryes.sqllineage.application.ai;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.wateryes.sqllineage.application.lineage.impact.ImpactAnalysisUseCase;
import com.wateryes.sqllineage.domain.ai.model.InsightSeverityEnum;
import com.wateryes.sqllineage.domain.lineage.model.ImpactResult;
import com.wateryes.sqllineage.infrastructure.persistence.entity.LineageAnalysisEntity;
import com.wateryes.sqllineage.infrastructure.persistence.mapper.LineageAnalysisMapper;
import com.wateryes.sqllineage.interfaces.rest.dto.InsightVO;
import org.springframework.stereotype.Service;
import org.springframework.util.StringUtils;

import java.time.Instant;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;

/**
 * 上下文洞察服务——规则引擎 + 5 分钟缓存
 */
@Service
public class InsightService {

    private static final long CACHE_TTL_MS = 5 * 60 * 1000L;

    private final ImpactAnalysisUseCase impactAnalysisUseCase;
    private final LineageAnalysisMapper analysisMapper;
    private final Map<String, CacheEntry> cache = new ConcurrentHashMap<>();

    public InsightService(ImpactAnalysisUseCase impactAnalysisUseCase,
                          LineageAnalysisMapper analysisMapper) {
        this.impactAnalysisUseCase = impactAnalysisUseCase;
        this.analysisMapper = analysisMapper;
    }

    /**
     * 获取上下文洞察列表
     *
     * @param context 上下文，如 table:orders 或 analysis:123
     * @return 洞察卡片
     */
    public List<InsightVO> listInsights(String context) {
        if (!StringUtils.hasText(context)) {
            return List.of();
        }
        String key = context.trim();
        CacheEntry cached = cache.get(key);
        if (cached != null && cached.expiresAt > System.currentTimeMillis()) {
            return cached.insights;
        }
        List<InsightVO> insights = buildInsights(key);
        cache.put(key, new CacheEntry(insights, System.currentTimeMillis() + CACHE_TTL_MS));
        return insights;
    }

    private List<InsightVO> buildInsights(String context) {
        List<InsightVO> list = new ArrayList<>();
        if (context.startsWith("table:")) {
            String tableName = context.substring("table:".length()).trim();
            if (!tableName.isEmpty()) {
                list.addAll(tableInsights(tableName));
            }
        } else if (context.startsWith("analysis:")) {
            try {
                Long id = Long.parseLong(context.substring("analysis:".length()).trim());
                list.addAll(analysisInsights(id));
            } catch (NumberFormatException ignored) {
                /* ignore */
            }
        }
        if (list.isEmpty()) {
            list.add(InsightVO.builder()
                    .severity(InsightSeverityEnum.INFO)
                    .title("暂无特殊洞察")
                    .detail("当前上下文未发现孤立节点或近期失败分析")
                    .actionLink("/data-browser")
                    .build());
        }
        return list;
    }

    private List<InsightVO> tableInsights(String tableName) {
        List<InsightVO> list = new ArrayList<>();
        try {
            ImpactResult impact = impactAnalysisUseCase.analyze(tableName, 3);
            int downstream = impact.getDirectDownstream().size() + impact.getIndirectDownstream().size();
            if (downstream == 0) {
                list.add(InsightVO.builder()
                        .severity(InsightSeverityEnum.WARN)
                        .title("可能为孤立表")
                        .detail("表 " + tableName + " 在血缘库中未发现下游依赖，变更影响面可能较小或元数据未同步")
                        .actionLink("/data-browser?table=" + tableName)
                        .build());
            } else if (downstream > 20) {
                list.add(InsightVO.builder()
                        .severity(InsightSeverityEnum.INFO)
                        .title("下游依赖较多")
                        .detail("表 " + tableName + " 下游约 " + downstream + " 张表，变更前建议生成影响报告")
                        .actionLink("/data-browser?table=" + tableName)
                        .build());
            }
        } catch (Exception ignored) {
            /* ignore */
        }
        return list;
    }

    private List<InsightVO> analysisInsights(Long analysisId) {
        List<InsightVO> list = new ArrayList<>();
        LineageAnalysisEntity analysis = analysisMapper.selectById(analysisId);
        if (analysis == null) {
            return list;
        }
        if ("CONFLICT".equals(analysis.getConfidence())) {
            list.add(InsightVO.builder()
                    .severity(InsightSeverityEnum.CRITICAL)
                    .title("解析冲突待审核")
                    .detail("分析 #" + analysisId + " 存在 parser 与 AI 冲突，请完成审核后再依赖其结果")
                    .actionLink("/lineage/" + analysisId)
                    .build());
        }
        if ("FAILED".equalsIgnoreCase(String.valueOf(analysis.getFlowState()))) {
            list.add(InsightVO.builder()
                    .severity(InsightSeverityEnum.WARN)
                    .title("分析失败")
                    .detail("分析 #" + analysisId + " 状态为失败，可在运维中心或流程跟踪查看错误日志")
                    .actionLink("/ops-center")
                    .build());
        }
        return list;
    }

    private record CacheEntry(List<InsightVO> insights, long expiresAt) {
    }
}
