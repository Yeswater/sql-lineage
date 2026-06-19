package com.wateryes.sqllineage.application.lineage.impact;

import com.wateryes.sqllineage.domain.lineage.model.ImpactResult.DownstreamTable;
import com.wateryes.sqllineage.infrastructure.persistence.entity.LineageRelationEntity;
import com.wateryes.sqllineage.infrastructure.persistence.mapper.LineageRelationMapper;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Component;

import java.util.*;

/**
 * BFS 下游遍历算法——从指定表出发，按广度优先向下游遍历所有关联表
 * <p>
 * 使用 LineageRelationMapper 查询 sourceTable 包含指定表的所有关系，
 * 支持去重、循环检测、最大深度控制。
 *
 * @author wateryes
 */
@Component
public class BFSImpactTraverser {

    private static final Logger log = LoggerFactory.getLogger(BFSImpactTraverser.class);

    private final LineageRelationMapper relationMapper;

    public BFSImpactTraverser(LineageRelationMapper relationMapper) {
        this.relationMapper = relationMapper;
    }

    /**
     * BFS 遍历下游表
     *
     * @param startTableName 起始表名
     * @param maxDepth       最大遍历深度
     * @return 下游表列表（包含 depth 和 relationType）
     */
    public List<DownstreamTable> traverse(String startTableName, int maxDepth) {
        if (startTableName == null || startTableName.isBlank()) {
            return List.of();
        }
        if (maxDepth <= 0) {
            return List.of();
        }

        // 已访问的表名集合（用于去重和循环检测）
        Set<String> visited = new HashSet<>();
        // 结果列表
        List<DownstreamTable> result = new ArrayList<>();

        // BFS 队列：元素为 [表名, 当前深度]
        Queue<BfsNode> queue = new LinkedList<>();
        queue.offer(new BfsNode(startTableName, 0));
        visited.add(startTableName);

        while (!queue.isEmpty()) {
            BfsNode current = queue.poll();
            String currentTable = current.tableName;
            int currentDepth = current.depth;

            // 达到最大深度时不再继续向下探索
            if (currentDepth >= maxDepth) {
                continue;
            }

            // 查询当前表作为源表的所有关系（下游）
            List<LineageRelationEntity> relations;
            try {
                relations = relationMapper.selectBySourceTable(currentTable);
            } catch (Exception e) {
                log.warn("查询下游关系失败: table={}, error={}", currentTable, e.getMessage());
                continue;
            }

            for (LineageRelationEntity relation : relations) {
                String targetTable = relation.getTargetTable();
                if (targetTable == null || targetTable.isBlank()) {
                    continue;
                }

                // 循环检测：如果 targetTable 已经在当前路径的祖先中，说明存在循环
                if (targetTable.equals(startTableName)) {
                    log.warn("检测到循环依赖: {} -> {}，跳过以避免无限循环", currentTable, targetTable);
                    continue;
                }

                // 计算该下游表出现的深度
                int targetDepth = currentDepth + 1;

                // 构建下游表信息
                DownstreamTable downstream = DownstreamTable.builder()
                        .tableName(targetTable)
                        .relationType(relation.getRelationType())
                        .depth(targetDepth)
                        .build();
                result.add(downstream);

                // 如果未访问过该表，加入队列继续向下探索
                if (visited.add(targetTable)) {
                    queue.offer(new BfsNode(targetTable, targetDepth));
                }
            }
        }

        log.info("BFS 下游遍历完成: startTable={}, maxDepth={}, found={} tables",
                startTableName, maxDepth, result.size());
        return result;
    }

    /**
     * BFS 节点——包含表名和当前深度
     */
    private static class BfsNode {
        final String tableName;
        final int depth;

        BfsNode(String tableName, int depth) {
            this.tableName = tableName;
            this.depth = depth;
        }
    }
}
