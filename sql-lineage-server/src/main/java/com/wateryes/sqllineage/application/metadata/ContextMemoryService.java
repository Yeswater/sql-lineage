package com.wateryes.sqllineage.application.metadata;

import com.fasterxml.jackson.core.type.TypeReference;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.wateryes.sqllineage.infrastructure.persistence.entity.LineageAnalysisEntity;
import com.wateryes.sqllineage.infrastructure.persistence.entity.LineageTableNodeEntity;
import com.wateryes.sqllineage.infrastructure.persistence.mapper.LineageAnalysisMapper;
import com.wateryes.sqllineage.infrastructure.persistence.mapper.LineageTableNodeMapper;
import com.wateryes.sqllineage.infrastructure.util.SqlNormalizer;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Service;

import java.util.*;
import java.util.stream.Collectors;

/**
 * OpenCode 格式的上下文记忆服务
 * <p>
 * 维护关键分析上下文的记忆，避免每次 AI 调用都传递完整历史。
 * 兼容 OpenCode 格式的键值对记忆结构：
 * <pre>
 * {
 *   "version": "1.0",
 *   "contexts": [
 *     {"key": "table:users", "value": "表 users 有 id,name,email 列", "ttl": 3600},
 *     {"key": "analysis:最近分析", "value": "涉及 users ↔ orders 的血缘关系", "ttl": 1800}
 *   ]
 * }
 * </pre>
 *
 * @author wateryes
 */
@Service
public class ContextMemoryService {

    private static final Logger log = LoggerFactory.getLogger(ContextMemoryService.class);

    /** 上下文记忆条目的默认 TTL（秒） */
    private static final long DEFAULT_TTL_SECONDS = 3600;

    /** 最大记忆条目数 */
    private static final int MAX_MEMORIES = 200;

    /** 每个表名最大记忆数 */
    private static final int MAX_PER_TABLE = 10;

    @Autowired
    private LineageAnalysisMapper analysisMapper;

    @Autowired
    private LineageTableNodeMapper tableNodeMapper;

    private final ObjectMapper objectMapper = new ObjectMapper();

    /** 内存记忆存储：key → { value, ttl, timestamp } */
    private final Map<String, MemoryEntry> memories = new LinkedHashMap<>() {
        @Override
        protected boolean removeEldestEntry(Map.Entry<String, MemoryEntry> eldest) {
            return size() > MAX_MEMORIES;
        }
    };

    /**
     * 记录分析结果到上下文记忆
     * <p>
     * 分析完成后调用，提取关键信息（表结构、血缘关系等）作为上下文记忆。
     *
     * @param analysisId 分析记录 ID
     */
    public void recordAnalysisMemory(Long analysisId) {
        if (analysisId == null) return;

        try {
            LineageAnalysisEntity analysis = analysisMapper.selectById(analysisId);
            if (analysis == null) return;

            List<LineageTableNodeEntity> nodes = tableNodeMapper.selectByAnalysisId(analysisId);

            // 记忆：SQL 摘要
            String sqlMd5 = SqlNormalizer.md5(analysis.getOriginalSql());
            String summary = analysis.getSummary() != null ? analysis.getSummary() : "无摘要";

            putMemory("sql:" + sqlMd5,
                    "SQL 摘要: " + summary + " | 类型: " + analysis.getSqlType(),
                    7200);

            // 记忆：每个表的列信息
            for (LineageTableNodeEntity node : nodes) {
                String key = "table:" + node.getTableName();
                List<String> existing = getExistingTableMemories(node.getTableName());

                String colInfo = node.getColumns() != null ? node.getColumns() : "无列信息";
                String typeInfo = node.getNodeType() != null ? node.getNodeType() : "unknown";

                // 合并列信息
                Set<String> allCols = new LinkedHashSet<>(existing);
                if (node.getColumns() != null) {
                    Arrays.stream(node.getColumns().split(","))
                            .map(String::trim).filter(s -> !s.isEmpty())
                            .forEach(allCols::add);
                }

                String value = "表 " + node.getTableName()
                        + " (" + typeInfo + ") 列: " + String.join(", ", allCols);
                putMemory(key, value, DEFAULT_TTL_SECONDS);
            }

            // 记忆：血缘关系
            if (nodes.size() > 1) {
                String sourceTables = nodes.stream()
                        .filter(n -> "source".equals(n.getNodeType()))
                        .map(LineageTableNodeEntity::getTableName)
                        .collect(Collectors.joining(", "));
                String targetTables = nodes.stream()
                        .filter(n -> "target".equals(n.getNodeType()))
                        .map(LineageTableNodeEntity::getTableName)
                        .collect(Collectors.joining(", "));

                if (!sourceTables.isEmpty() && !targetTables.isEmpty()) {
                    putMemory("lineage:" + sourceTables + "→" + targetTables,
                            sourceTables + " 的数据流向 " + targetTables,
                            DEFAULT_TTL_SECONDS);
                }
            }

            log.debug("已记录分析上下文记忆: analysisId={}, nodes={}", analysisId, nodes.size());
        } catch (Exception e) {
            log.warn("记录上下文记忆失败: analysisId={}", analysisId, e);
        }
    }

    /**
     * 获取与 SQL 相关的上下文记忆
     * <p>
     * 在 AI 调用前调用，将相关上下文注入 prompt。
     *
     * @param sqlText    SQL 文本
     * @param tableNames 涉及的表名
     * @return 上下文记忆的 JSON 字符串
     */
    public String getRelevantContext(String sqlText, Set<String> tableNames) {
        cleanExpired();

        List<Map<String, Object>> contexts = new ArrayList<>();

        // 查找相关表名的记忆
        if (tableNames != null) {
            for (String tableName : tableNames) {
                String key = "table:" + tableName;
                MemoryEntry entry = memories.get(key);
                if (entry != null) {
                    Map<String, Object> ctx = new LinkedHashMap<>();
                    ctx.put("key", key);
                    ctx.put("value", entry.value);
                    ctx.put("ttl", entry.ttl);
                    contexts.add(ctx);
                }
            }
        }

        // 查找最近的血缘分析记忆
        memories.forEach((key, entry) -> {
            if (key.startsWith("lineage:") && contexts.size() < 20) {
                // 检查是否与当前表名相关
                if (tableNames != null && tableNames.stream().anyMatch(t -> key.contains(t))) {
                    Map<String, Object> ctx = new LinkedHashMap<>();
                    ctx.put("key", key);
                    ctx.put("value", entry.value);
                    ctx.put("ttl", entry.ttl);
                    contexts.add(ctx);
                }
            }
        });

        // 查找相关的 SQL 摘要
        if (sqlText != null) {
            String sqlMd5 = SqlNormalizer.md5(sqlText);
            MemoryEntry sqlEntry = memories.get("sql:" + sqlMd5);
            if (sqlEntry == null) {
                // 尝试查找相似的 SQL（通过表名关联）
                memories.forEach((key, entry) -> {
                    if (key.startsWith("sql:") && contexts.size() < 10) {
                        contexts.add(Map.of("key", key, "value", entry.value, "ttl", entry.ttl));
                    }
                });
            } else {
                contexts.add(Map.of("key", "sql:" + sqlMd5, "value", sqlEntry.value, "ttl", sqlEntry.ttl));
            }
        }

        // 构建 OpenCode 兼容格式
        Map<String, Object> result = new LinkedHashMap<>();
        result.put("version", "1.0");
        result.put("contexts", contexts);

        try {
            return objectMapper.writeValueAsString(result);
        } catch (Exception e) {
            return "{}";
        }
    }

    /**
     * 获取所有当前上下文记忆（OpenCode 格式）
     */
    public String getAllMemories() {
        cleanExpired();

        List<Map<String, Object>> contexts = new ArrayList<>();
        memories.forEach((key, entry) -> {
            Map<String, Object> ctx = new LinkedHashMap<>();
            ctx.put("key", key);
            ctx.put("value", entry.value);
            ctx.put("ttl", entry.ttl);
            contexts.add(ctx);
        });

        Map<String, Object> result = new LinkedHashMap<>();
        result.put("version", "1.0");
        result.put("contexts", contexts);

        try {
            return objectMapper.writerWithDefaultPrettyPrinter().writeValueAsString(result);
        } catch (Exception e) {
            return "{}";
        }
    }

    /**
     * 清除所有记忆
     */
    public void clearMemories() {
        memories.clear();
        log.info("已清除所有上下文记忆");
    }

    /**
     * 存储上下文记忆
     */
    private void putMemory(String key, String value, long ttlSeconds) {
        memories.put(key, new MemoryEntry(value, ttlSeconds, System.currentTimeMillis()));
    }

    /**
     * 获取已有内存中某个表的所有列
     */
    private List<String> getExistingTableMemories(String tableName) {
        MemoryEntry entry = memories.get("table:" + tableName);
        if (entry == null || entry.value == null) return Collections.emptyList();

        // 解析列信息：格式为 "表 xxx (source) 列: col1, col2"
        int colonIdx = entry.value.lastIndexOf("列: ");
        if (colonIdx >= 0) {
            String cols = entry.value.substring(colonIdx + 3);
            return Arrays.stream(cols.split(","))
                    .map(String::trim).filter(s -> !s.isEmpty())
                    .toList();
        }
        return Collections.emptyList();
    }

    /**
     * 清理过期条目
     */
    private void cleanExpired() {
        long now = System.currentTimeMillis();
        memories.entrySet().removeIf(e -> e.getValue().isExpired(now));
    }

    /**
     * 记忆条目
     */
    private static class MemoryEntry {
        final String value;
        final long ttl;         // TTL（秒）
        final long timestamp;   // 创建时间戳（毫秒）

        MemoryEntry(String value, long ttl, long timestamp) {
            this.value = value;
            this.ttl = ttl;
            this.timestamp = timestamp;
        }

        boolean isExpired(long now) {
            return (now - timestamp) > ttl * 1000;
        }
    }
}
