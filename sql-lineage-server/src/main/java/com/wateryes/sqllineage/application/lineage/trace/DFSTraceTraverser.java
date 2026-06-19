package com.wateryes.sqllineage.application.lineage.trace;

import com.wateryes.sqllineage.domain.lineage.model.TraceResult;
import com.wateryes.sqllineage.domain.lineage.model.TraceResult.UpstreamTable;
import com.wateryes.sqllineage.infrastructure.persistence.entity.LineageRelationEntity;
import com.wateryes.sqllineage.infrastructure.persistence.mapper.LineageRelationMapper;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Component;

import java.util.*;

/**
 * DFS 上游遍历算法——从指定表出发，按深度优先向上游遍历所有关联表
 *
 * @author wateryes
 */
@Component
public class DFSTraceTraverser {

    private static final Logger log = LoggerFactory.getLogger(DFSTraceTraverser.class);

    private final LineageRelationMapper relationMapper;

    public DFSTraceTraverser(LineageRelationMapper relationMapper) {
        this.relationMapper = relationMapper;
    }

    /**
     * DFS 遍历上游表
     *
     * @param startTableName 起始表名
     * @param maxDepth       最大遍历深度
     * @return 上游表列表（包含 depth 和 relationType）
     */
    public List<UpstreamTable> traverse(String startTableName, int maxDepth) {
        if (startTableName == null || startTableName.isBlank() || maxDepth <= 0) {
            return List.of();
        }

        Set<String> visited = new HashSet<>();
        List<UpstreamTable> result = new ArrayList<>();

        dfs(startTableName, 0, maxDepth, visited, result);

        log.info("DFS 上游遍历完成: startTable={}, maxDepth={}, found={} tables",
                startTableName, maxDepth, result.size());
        return result;
    }

    private void dfs(String currentTable, int currentDepth, int maxDepth,
                     Set<String> visited, List<UpstreamTable> result) {
        if (currentDepth >= maxDepth) {
            return;
        }

        List<LineageRelationEntity> relations;
        try {
            relations = relationMapper.selectByTargetTable(currentTable);
        } catch (Exception e) {
            log.warn("查询上游关系失败: table={}, error={}", currentTable, e.getMessage());
            return;
        }

        for (LineageRelationEntity relation : relations) {
            String sourceTable = relation.getSourceTable();
            if (sourceTable == null || sourceTable.isBlank()) {
                continue;
            }

            if (visited.contains(sourceTable)) {
                log.warn("检测到循环依赖: {} <- {}, 跳过", sourceTable, currentTable);
                continue;
            }

            int sourceDepth = currentDepth + 1;

            UpstreamTable upstream = UpstreamTable.builder()
                    .tableName(sourceTable)
                    .relationType(relation.getRelationType())
                    .depth(sourceDepth)
                    .build();
            result.add(upstream);

            visited.add(sourceTable);
            dfs(sourceTable, sourceDepth, maxDepth, visited, result);
        }
    }
}
