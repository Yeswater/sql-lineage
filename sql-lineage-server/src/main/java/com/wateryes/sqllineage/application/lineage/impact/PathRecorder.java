package com.wateryes.sqllineage.application.lineage.impact;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Component;

import java.util.*;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.CopyOnWriteArrayList;

/**
 * 影响路径记录器——记录一条完整的影响路径：起始表 → 中间表序列 → 目标表
 * <p>
 * 线程安全，适用于 BFS/DFS 遍历过程中并发记录多条路径。
 *
 * @author wateryes
 */
@Component
public class PathRecorder {

    private static final Logger log = LoggerFactory.getLogger(PathRecorder.class);

    /** 所有记录的路径 */
    private final List<ImpactPath> allPaths = new CopyOnWriteArrayList<>();

    /** 按起始表索引的路径 */
    private final Map<String, List<ImpactPath>> fromTableIndex = new ConcurrentHashMap<>();

    /** 按目标表索引的路径 */
    private final Map<String, List<ImpactPath>> toTableIndex = new ConcurrentHashMap<>();

    /**
     * 记录一条完整的影响路径
     *
     * @param fromTable    起始表名
     * @param toTable      目标表名
     * @param relationType 关系类型
     * @param depth        深度
     * @param sqlSource    SQL 来源（可选）
     */
    public void recordPath(String fromTable, String toTable, String relationType,
                           int depth, String sqlSource) {
        List<String> pathSegments = new ArrayList<>();
        pathSegments.add(fromTable);
        pathSegments.add(toTable);

        List<String> sqlSources = sqlSource != null ? List.of(sqlSource) : List.of();

        ImpactPath path = new ImpactPath(pathSegments, relationType, depth, sqlSources);
        allPaths.add(path);

        fromTableIndex.computeIfAbsent(fromTable, k -> new CopyOnWriteArrayList<>()).add(path);
        toTableIndex.computeIfAbsent(toTable, k -> new CopyOnWriteArrayList<>()).add(path);

        log.debug("记录影响路径: {} -> {}, depth={}, relationType={}", fromTable, toTable, depth, relationType);
    }

    /**
     * 获取所有记录的路径
     */
    public List<ImpactPath> getAllPaths() {
        return Collections.unmodifiableList(allPaths);
    }

    /**
     * 获取指定表作为起始表的所有路径
     *
     * @param tableName 表名
     * @return 路径列表
     */
    public List<ImpactPath> getPathsByFromTable(String tableName) {
        return fromTableIndex.getOrDefault(tableName, List.of());
    }

    /**
     * 获取指定表作为目标表的所有路径
     *
     * @param tableName 表名
     * @return 路径列表
     */
    public List<ImpactPath> getPathsByToTable(String tableName) {
        return toTableIndex.getOrDefault(tableName, List.of());
    }

    /**
     * 清除所有记录的路径
     */
    public void clear() {
        allPaths.clear();
        fromTableIndex.clear();
        toTableIndex.clear();
    }

    /**
     * 路径记录
     */
    public static class ImpactPath {

        private final List<String> pathSegments;
        private final String relationType;
        private final int depth;
        private final List<String> sqlSources;

        public ImpactPath(List<String> pathSegments, String relationType,
                          int depth, List<String> sqlSources) {
            this.pathSegments = Collections.unmodifiableList(new ArrayList<>(pathSegments));
            this.relationType = relationType;
            this.depth = depth;
            this.sqlSources = sqlSources != null
                    ? Collections.unmodifiableList(new ArrayList<>(sqlSources))
                    : List.of();
        }

        public List<String> getPathSegments() {
            return pathSegments;
        }

        public String getRelationType() {
            return relationType;
        }

        public int getDepth() {
            return depth;
        }

        public List<String> getSqlSources() {
            return sqlSources;
        }
    }
}
