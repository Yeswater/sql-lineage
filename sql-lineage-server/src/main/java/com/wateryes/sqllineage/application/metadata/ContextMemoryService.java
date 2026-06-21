package com.wateryes.sqllineage.application.metadata;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.fasterxml.jackson.core.type.TypeReference;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.wateryes.sqllineage.infrastructure.persistence.entity.ContextMemoryEntity;
import com.wateryes.sqllineage.infrastructure.persistence.entity.LineageAnalysisEntity;
import com.wateryes.sqllineage.infrastructure.persistence.entity.LineageTableNodeEntity;
import com.wateryes.sqllineage.infrastructure.persistence.mapper.ContextMemoryMapper;
import com.wateryes.sqllineage.infrastructure.persistence.mapper.LineageAnalysisMapper;
import com.wateryes.sqllineage.infrastructure.persistence.mapper.LineageTableNodeMapper;
import com.wateryes.sqllineage.infrastructure.util.SqlNormalizer;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Service;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.stream.Collectors;

/**
 * OpenCode 格式的上下文记忆服务（PostgreSQL 持久化）
 */
@Service
public class ContextMemoryService {

    private static final Logger log = LoggerFactory.getLogger(ContextMemoryService.class);

    /** 上下文记忆条目的默认 TTL（秒） */
    private static final long DEFAULT_TTL_SECONDS = 3600;

    /** 最大记忆条目数 */
    private static final int MAX_MEMORIES = 200;

    private final LineageAnalysisMapper analysisMapper;
    private final LineageTableNodeMapper tableNodeMapper;
    private final ContextMemoryMapper contextMemoryMapper;
    private final ObjectMapper objectMapper;

    public ContextMemoryService(LineageAnalysisMapper analysisMapper,
                                LineageTableNodeMapper tableNodeMapper,
                                ContextMemoryMapper contextMemoryMapper,
                                ObjectMapper objectMapper) {
        this.analysisMapper = analysisMapper;
        this.tableNodeMapper = tableNodeMapper;
        this.contextMemoryMapper = contextMemoryMapper;
        this.objectMapper = objectMapper;
    }

    /**
     * 记录分析结果到上下文记忆
     */
    public void recordAnalysisMemory(Long analysisId) {
        if (analysisId == null) {
            return;
        }
        try {
            LineageAnalysisEntity analysis = analysisMapper.selectById(analysisId);
            if (analysis == null) {
                return;
            }
            List<LineageTableNodeEntity> nodes = tableNodeMapper.selectByAnalysisId(analysisId);
            String sqlMd5 = SqlNormalizer.md5(analysis.getOriginalSql());
            String summary = analysis.getSummary() != null ? analysis.getSummary() : "无摘要";

            putMemory("sql:" + sqlMd5,
                    "SQL 摘要: " + summary + " | 类型: " + analysis.getSqlType(),
                    7200);

            for (LineageTableNodeEntity node : nodes) {
                String key = "table:" + node.getTableName();
                List<String> existing = getExistingTableMemories(node.getTableName());
                Set<String> allCols = new LinkedHashSet<>(existing);
                if (node.getColumns() != null) {
                    Arrays.stream(node.getColumns().split(","))
                            .map(String::trim).filter(s -> !s.isEmpty())
                            .forEach(allCols::add);
                }
                String typeInfo = node.getNodeType() != null ? node.getNodeType() : "unknown";
                String value = "表 " + node.getTableName()
                        + " (" + typeInfo + ") 列: " + String.join(", ", allCols);
                putMemory(key, value, DEFAULT_TTL_SECONDS);
            }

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
            trimGlobalLimit();
            log.debug("已记录分析上下文记忆: analysisId={}, nodes={}", analysisId, nodes.size());
        } catch (Exception e) {
            log.warn("记录上下文记忆失败: analysisId={}", analysisId, e);
        }
    }

    /**
     * 获取与 SQL 相关的上下文记忆
     */
    public String getRelevantContext(String sqlText, Set<String> tableNames) {
        cleanExpired();
        List<Map<String, Object>> contexts = new ArrayList<>();

        if (tableNames != null) {
            for (String tableName : tableNames) {
                ContextMemoryEntity entry = contextMemoryMapper.selectByMemoryKey("table:" + tableName);
                if (entry != null && !isExpired(entry)) {
                    contexts.add(toContextMap(entry));
                }
            }
        }

        List<ContextMemoryEntity> lineageEntries = contextMemoryMapper.selectByKeyPrefix("lineage:");
        for (ContextMemoryEntity entry : lineageEntries) {
            if (contexts.size() >= 20 || isExpired(entry)) {
                continue;
            }
            if (tableNames != null && tableNames.stream().anyMatch(t -> entry.getMemoryKey().contains(t))) {
                contexts.add(toContextMap(entry));
            }
        }

        if (sqlText != null) {
            String sqlMd5 = SqlNormalizer.md5(sqlText);
            ContextMemoryEntity sqlEntry = contextMemoryMapper.selectByMemoryKey("sql:" + sqlMd5);
            if (sqlEntry != null && !isExpired(sqlEntry)) {
                contexts.add(toContextMap(sqlEntry));
            }
        }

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
        List<ContextMemoryEntity> all = contextMemoryMapper.selectList(
                new LambdaQueryWrapper<ContextMemoryEntity>().orderByDesc(ContextMemoryEntity::getGmtModified));
        List<Map<String, Object>> contexts = new ArrayList<>();
        for (ContextMemoryEntity entry : all) {
            if (!isExpired(entry)) {
                contexts.add(toContextMap(entry));
            }
        }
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
        contextMemoryMapper.delete(new LambdaQueryWrapper<>());
        log.info("已清除所有上下文记忆");
    }

    private void putMemory(String key, String value, long ttlSeconds) {
        long now = System.currentTimeMillis();
        ContextMemoryEntity existing = contextMemoryMapper.selectByMemoryKey(key);
        if (existing != null) {
            existing.setMemoryValue(value);
            existing.setTtlSeconds(ttlSeconds);
            existing.setCreatedEpochMs(now);
            contextMemoryMapper.updateById(existing);
        } else {
            contextMemoryMapper.insert(ContextMemoryEntity.builder()
                    .memoryKey(key)
                    .memoryValue(value)
                    .ttlSeconds(ttlSeconds)
                    .createdEpochMs(now)
                    .build());
        }
    }

    private List<String> getExistingTableMemories(String tableName) {
        ContextMemoryEntity entry = contextMemoryMapper.selectByMemoryKey("table:" + tableName);
        if (entry == null || entry.getMemoryValue() == null) {
            return List.of();
        }
        int colonIdx = entry.getMemoryValue().lastIndexOf("列: ");
        if (colonIdx >= 0) {
            String cols = entry.getMemoryValue().substring(colonIdx + 3);
            return Arrays.stream(cols.split(","))
                    .map(String::trim).filter(s -> !s.isEmpty())
                    .toList();
        }
        return List.of();
    }

    private void cleanExpired() {
        contextMemoryMapper.deleteExpired(System.currentTimeMillis());
    }

    private void trimGlobalLimit() {
        Long count = contextMemoryMapper.selectCount(new LambdaQueryWrapper<>());
        if (count != null && count > MAX_MEMORIES) {
            List<ContextMemoryEntity> oldest = contextMemoryMapper.selectList(
                    new LambdaQueryWrapper<ContextMemoryEntity>()
                            .orderByAsc(ContextMemoryEntity::getGmtCreate)
                            .last("LIMIT " + (count - MAX_MEMORIES)));
            for (ContextMemoryEntity entity : oldest) {
                contextMemoryMapper.deleteById(entity.getId());
            }
        }
    }

    private boolean isExpired(ContextMemoryEntity entry) {
        if (entry.getCreatedEpochMs() == null || entry.getTtlSeconds() == null) {
            return false;
        }
        return System.currentTimeMillis() > entry.getCreatedEpochMs() + entry.getTtlSeconds() * 1000;
    }

    private Map<String, Object> toContextMap(ContextMemoryEntity entry) {
        Map<String, Object> ctx = new LinkedHashMap<>();
        ctx.put("key", entry.getMemoryKey());
        ctx.put("value", entry.getMemoryValue());
        ctx.put("ttl", entry.getTtlSeconds());
        return ctx;
    }
}
