package com.wateryes.sqllineage.application.lineage.impact;

import com.wateryes.sqllineage.domain.lineage.model.ImpactResult;
import com.wateryes.sqllineage.domain.lineage.model.ImpactResult.DownstreamTable;
import com.wateryes.sqllineage.domain.lineage.model.ImpactResult.ImpactPath;
import com.wateryes.sqllineage.domain.shared.BizCode;
import com.wateryes.sqllineage.domain.shared.BusinessException;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Service;

import java.util.*;
import java.util.stream.Collectors;

/**
 * 影响分析用例——分析某张表变更时，会影响到哪些下游表
 * <p>
 * 组合 BFSImpactTraverser + PathRecorder，返回完整的 ImpactResult。
 *
 * @author wateryes
 */
@Service
public class ImpactAnalysisUseCase {

    private static final Logger log = LoggerFactory.getLogger(ImpactAnalysisUseCase.class);

    /** 默认最大遍历深度 */
    private static final int DEFAULT_MAX_DEPTH = 5;

    private final BFSImpactTraverser bfsTraverser;
    private final PathRecorder pathRecorder;

    public ImpactAnalysisUseCase(BFSImpactTraverser bfsTraverser, PathRecorder pathRecorder) {
        this.bfsTraverser = bfsTraverser;
        this.pathRecorder = pathRecorder;
    }

    /**
     * 执行影响分析
     *
     * @param tableName 起始表名
     * @param maxDepth  最大遍历深度（为空则使用默认值 5）
     * @return 影响分析结果
     */
    public ImpactResult analyze(String tableName, Integer maxDepth) {
        if (tableName == null || tableName.isBlank()) {
            throw new BusinessException(BizCode.BAD_REQUEST, "表名不能为空");
        }

        int depth = (maxDepth != null && maxDepth > 0) ? maxDepth : DEFAULT_MAX_DEPTH;

        log.info("开始影响分析: tableName={}, maxDepth={}", tableName, depth);

        // 1. 清空上次记录的路径
        pathRecorder.clear();

        // 2. BFS 遍历下游
        List<DownstreamTable> allDownstream = bfsTraverser.traverse(tableName, depth);

        // 3. 区分直接下游和间接下游，同时记录路径
        List<DownstreamTable> directDownstream = new ArrayList<>();
        List<DownstreamTable> indirectDownstream = new ArrayList<>();

        // 用于去重路径的集合，避免重复记录
        Set<String> recordedPairs = new HashSet<>();

        for (DownstreamTable dt : allDownstream) {
            // 区分直接/间接下游
            if (dt.getDepth() == 1) {
                directDownstream.add(dt);
            } else {
                indirectDownstream.add(dt);
            }

            // 记录路径（避免重复）
            String pairKey = tableName + "->" + dt.getTableName() + "@" + dt.getDepth();
            if (recordedPairs.add(pairKey)) {
                pathRecorder.recordPath(
                        tableName,
                        dt.getTableName(),
                        dt.getRelationType(),
                        dt.getDepth(),
                        null
                );
            }
        }

        // 4. 整理路径到返回结果
        List<ImpactPath> impactPaths = pathRecorder.getAllPaths().stream()
                .map(p -> ImpactPath.builder()
                        .path(p.getPathSegments())
                        .sqlSources(p.getSqlSources())
                        .build())
                .collect(Collectors.toList());

        // 5. 构建返回结果
        ImpactResult result = ImpactResult.builder()
                .tableName(tableName)
                .directDownstream(directDownstream)
                .indirectDownstream(indirectDownstream)
                .totalAffectedN(directDownstream.size() + indirectDownstream.size())
                .paths(impactPaths)
                .build();

        log.info("影响分析完成: tableName={}, totalAffected={}",
                tableName, result.getTotalAffectedN());
        return result;
    }
}
