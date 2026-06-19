package com.wateryes.sqllineage.application.lineage.trace;

import com.wateryes.sqllineage.domain.lineage.model.TraceResult;
import com.wateryes.sqllineage.domain.lineage.model.TraceResult.TracePath;
import com.wateryes.sqllineage.domain.lineage.model.TraceResult.UpstreamTable;
import com.wateryes.sqllineage.domain.shared.BizCode;
import com.wateryes.sqllineage.domain.shared.BusinessException;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Service;

import java.util.ArrayList;
import java.util.List;
import java.util.stream.Collectors;

/**
 * 溯源分析用例——分析某张表的数据来源于哪些上游表
 * <p>
 * 组合 DFSTraceTraverser，返回完整的 TraceResult。
 *
 * @author wateryes
 */
@Service
public class TraceAnalysisUseCase {

    private static final Logger log = LoggerFactory.getLogger(TraceAnalysisUseCase.class);

    /** 默认最大遍历深度 */
    private static final int DEFAULT_MAX_DEPTH = 5;

    private final DFSTraceTraverser dfsTraverser;

    public TraceAnalysisUseCase(DFSTraceTraverser dfsTraverser) {
        this.dfsTraverser = dfsTraverser;
    }

    /**
     * 执行溯源分析
     *
     * @param tableName 被分析的表名
     * @param maxDepth  最大遍历深度（为空则使用默认值 5）
     * @return 溯源分析结果
     */
    public TraceResult analyze(String tableName, Integer maxDepth) {
        if (tableName == null || tableName.isBlank()) {
            throw new BusinessException(BizCode.BAD_REQUEST, "表名不能为空");
        }

        int depth = (maxDepth != null && maxDepth > 0) ? maxDepth : DEFAULT_MAX_DEPTH;

        log.info("开始溯源分析: tableName={}, maxDepth={}", tableName, depth);

        // 1. DFS 遍历上游
        List<UpstreamTable> allUpstream = dfsTraverser.traverse(tableName, depth);

        // 2. 区分直接上游和间接上游
        List<UpstreamTable> directUpstream = new ArrayList<>();
        List<UpstreamTable> indirectUpstream = new ArrayList<>();

        for (UpstreamTable ut : allUpstream) {
            if (ut.getDepth() == 1) {
                directUpstream.add(ut);
            } else {
                indirectUpstream.add(ut);
            }
        }

        // 3. 构建溯源路径
        List<TracePath> tracePaths = allUpstream.stream()
                .map(ut -> TracePath.builder()
                        .path(List.of(ut.getTableName(), tableName))
                        .sqlSources(List.of())
                        .build())
                .collect(Collectors.toList());

        // 4. 构建返回结果
        TraceResult result = TraceResult.builder()
                .tableName(tableName)
                .directUpstream(directUpstream)
                .indirectUpstream(indirectUpstream)
                .totalAffectedN(directUpstream.size() + indirectUpstream.size())
                .paths(tracePaths)
                .build();

        log.info("溯源分析完成: tableName={}, totalAffected={}",
                tableName, result.getTotalAffectedN());
        return result;
    }
}
