package com.wateryes.sqllineage.infrastructure.lineage;

import com.fasterxml.jackson.core.type.TypeReference;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.wateryes.sqllineage.domain.lineage.model.ColumnInfo;
import com.wateryes.sqllineage.domain.lineage.model.SchemaProvider;
import com.wateryes.sqllineage.infrastructure.persistence.entity.IngestedTableEntity;
import com.wateryes.sqllineage.infrastructure.persistence.mapper.IngestedTableMapper;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Component;

import java.util.*;
import java.util.stream.Collectors;

/**
 * 基于基线元数据的 Schema 提供者
 * <p>
 * 从 ingested_table 表中查询已导入的元数据，解析 columns JSON 字段，
 * 将基线表定义转为 {@link ColumnInfo} 列表供消歧和通配符展开使用。
 */
@Component
public class IngestedTableSchemaProvider implements SchemaProvider {

    private static final Logger log = LoggerFactory.getLogger(IngestedTableSchemaProvider.class);

    private final IngestedTableMapper ingestedTableMapper;
    private final ObjectMapper objectMapper;

    public IngestedTableSchemaProvider(IngestedTableMapper ingestedTableMapper,
                                       ObjectMapper objectMapper) {
        this.ingestedTableMapper = ingestedTableMapper;
        this.objectMapper = objectMapper;
    }

    @Override
    public List<ColumnInfo> getColumns(String tableName) {
        if (tableName == null || tableName.isBlank()) {
            return List.of();
        }

        // 提取裸表名（去除 schema 前缀）
        String bareName = extractBareTableName(tableName);

        List<IngestedTableEntity> entities = ingestedTableMapper.selectByTableName(bareName);
        if (entities.isEmpty()) {
            log.debug("未找到表 [{}] 的基线元数据", tableName);
            return List.of();
        }

        // 取最新一条记录的 columns 字段
        IngestedTableEntity entity = entities.get(0);
        return parseColumns(entity.getColumns());
    }

    @Override
    public Map<String, List<ColumnInfo>> getSchemas(List<String> tableNames) {
        if (tableNames == null || tableNames.isEmpty()) {
            return Map.of();
        }

        Map<String, List<ColumnInfo>> result = new LinkedHashMap<>();

        for (String tableName : tableNames) {
            List<ColumnInfo> columns = getColumns(tableName);
            if (!columns.isEmpty()) {
                result.put(tableName, columns);
            }
        }

        return result;
    }

    /**
     * 将 ingested_table 的 columns JSON 串解析为 ColumnInfo 列表
     * <p>
     * JSON 格式示例：[{"name":"id","type":"bigint","comment":"主键"}, ...]
     */
    private List<ColumnInfo> parseColumns(String columnsJson) {
        if (columnsJson == null || columnsJson.isBlank()) {
            return List.of();
        }

        try {
            List<Map<String, Object>> rawColumns = objectMapper.readValue(
                    columnsJson, new TypeReference<List<Map<String, Object>>>() {});

            return rawColumns.stream()
                    .map(this::toColumnInfo)
                    .filter(Objects::nonNull)
                    .collect(Collectors.toList());
        } catch (Exception e) {
            log.warn("解析 columns JSON 失败: {}", e.getMessage());
            return List.of();
        }
    }

    /**
     * 将 JSON 中的单个列定义转为 ColumnInfo
     */
    private ColumnInfo toColumnInfo(Map<String, Object> raw) {
        Object name = raw.get("name");
        if (name == null) {
            return null;
        }

        return ColumnInfo.builder()
                .columnName(name.toString())
                .dataType(raw.get("type") != null ? raw.get("type").toString() : null)
                .comment(raw.get("comment") != null ? raw.get("comment").toString() : null)
                .build();
    }

    /**
     * 从 schema.table 格式中提取裸表名
     */
    private String extractBareTableName(String tableName) {
        int dotIndex = tableName.lastIndexOf('.');
        return (dotIndex >= 0) ? tableName.substring(dotIndex + 1) : tableName;
    }
}
