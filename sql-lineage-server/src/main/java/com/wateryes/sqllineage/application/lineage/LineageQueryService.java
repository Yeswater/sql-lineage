package com.wateryes.sqllineage.application.lineage;

import com.wateryes.sqllineage.application.lineage.impact.ImpactAnalysisUseCase;
import com.wateryes.sqllineage.application.lineage.trace.TraceAnalysisUseCase;
import com.wateryes.sqllineage.domain.lineage.model.ImpactResult;
import com.wateryes.sqllineage.domain.lineage.model.TraceResult;
import com.wateryes.sqllineage.interfaces.rest.dto.LineageBrowseVO;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Service;

import java.util.List;
import java.util.stream.Collectors;
import java.util.stream.Stream;

/**
 * 血缘查询服务
 * <p>
 * 统一血缘浏览入口，组合影响分析（下游）和溯源分析（上游）能力。
 * 供 LineageBrowseController 调用。
 *
 * @author wateryes
 */
@Service
public class LineageQueryService {

    private static final Logger log = LoggerFactory.getLogger(LineageQueryService.class);

    private final ImpactAnalysisUseCase impactAnalysisUseCase;
    private final TraceAnalysisUseCase traceAnalysisUseCase;

    public LineageQueryService(ImpactAnalysisUseCase impactAnalysisUseCase,
                               TraceAnalysisUseCase traceAnalysisUseCase) {
        this.impactAnalysisUseCase = impactAnalysisUseCase;
        this.traceAnalysisUseCase = traceAnalysisUseCase;
    }

    /**
     * 浏览血缘关系
     *
     * @param tableName 被分析的表名
     * @param direction 方向：upstream（仅上游）/ downstream（仅下游）/ both（上下游）
     * @param depth     最大遍历深度
     * @return 血缘浏览结果
     */
    public LineageBrowseVO browse(String tableName, String direction, int depth) {
        log.info("浏览血缘关系: tableName={}, direction={}, depth={}", tableName, direction, depth);

        List<LineageBrowseVO.TableNode> upstream = List.of();
        List<LineageBrowseVO.TableNode> downstream = List.of();
        String upstreamSummary = "未找到上游血缘关系";
        String downstreamSummary = "未找到下游血缘关系";

        // 查询上游（溯源）
        if ("upstream".equals(direction) || "both".equals(direction)) {
            TraceResult traceResult = traceAnalysisUseCase.analyze(tableName, depth);
            upstream = toTableNodes(traceResult.getDirectUpstream(), traceResult.getIndirectUpstream());
            int total = traceResult.getTotalAffectedN() != null ? traceResult.getTotalAffectedN() : 0;
            upstreamSummary = total > 0
                    ? "涉及 " + depth + " 层、" + total + " 张上游表"
                    : "未找到上游血缘关系";
        }

        // 查询下游（影响）
        if ("downstream".equals(direction) || "both".equals(direction)) {
            ImpactResult impactResult = impactAnalysisUseCase.analyze(tableName, depth);
            downstream = toTableNodes(impactResult.getDirectDownstream(), impactResult.getIndirectDownstream());
            int total = impactResult.getTotalAffectedN() != null ? impactResult.getTotalAffectedN() : 0;
            downstreamSummary = total > 0
                    ? "涉及 " + depth + " 层、" + total + " 张下游表"
                    : "未找到下游血缘关系";
        }

        return LineageBrowseVO.builder()
                .upstream(upstream)
                .downstream(downstream)
                .upstreamSummary(upstreamSummary)
                .downstreamSummary(downstreamSummary)
                .build();
    }

    /**
     * 将上游表列表转换为 TableNode 列表
     */
    private List<LineageBrowseVO.TableNode> toTableNodes(
            List<?> direct, List<?> indirect) {
        Stream<LineageBrowseVO.TableNode> directStream = direct != null
                ? direct.stream().map(this::toTableNode)
                : Stream.empty();
        Stream<LineageBrowseVO.TableNode> indirectStream = indirect != null
                ? indirect.stream().map(this::toTableNode)
                : Stream.empty();
        return Stream.concat(directStream, indirectStream).collect(Collectors.toList());
    }

    /**
     * 将上游或下游表对象转换为 TableNode
     */
    private LineageBrowseVO.TableNode toTableNode(Object obj) {
        if (obj instanceof TraceResult.UpstreamTable ut) {
            return LineageBrowseVO.TableNode.builder()
                    .tableName(ut.getTableName())
                    .relationType(ut.getRelationType())
                    .depth(ut.getDepth())
                    .build();
        }
        if (obj instanceof ImpactResult.DownstreamTable dt) {
            return LineageBrowseVO.TableNode.builder()
                    .tableName(dt.getTableName())
                    .relationType(dt.getRelationType())
                    .depth(dt.getDepth())
                    .build();
        }
        return LineageBrowseVO.TableNode.builder()
                .tableName(obj.toString())
                .build();
    }
}
