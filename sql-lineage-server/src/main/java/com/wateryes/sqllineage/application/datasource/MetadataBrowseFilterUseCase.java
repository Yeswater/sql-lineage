package com.wateryes.sqllineage.application.datasource;

import com.fasterxml.jackson.core.type.TypeReference;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.wateryes.sqllineage.infrastructure.persistence.entity.DatasourceEntity;
import com.wateryes.sqllineage.infrastructure.persistence.entity.TableMetadataEntity;
import com.wateryes.sqllineage.infrastructure.persistence.mapper.DatasourceMapper;
import com.wateryes.sqllineage.infrastructure.persistence.mapper.TableMetadataMapper;
import org.springframework.stereotype.Service;

import java.util.ArrayList;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.TreeSet;

/**
 * 血缘浏览筛选项用例——基于已同步的 table_metadata
 */
@Service
public class MetadataBrowseFilterUseCase {

    private final TableMetadataMapper tableMetadataMapper;
    private final DatasourceMapper datasourceMapper;
    private final ObjectMapper objectMapper;

    public MetadataBrowseFilterUseCase(TableMetadataMapper tableMetadataMapper,
                                       DatasourceMapper datasourceMapper,
                                       ObjectMapper objectMapper) {
        this.tableMetadataMapper = tableMetadataMapper;
        this.datasourceMapper = datasourceMapper;
        this.objectMapper = objectMapper;
    }

    /**
     * 是否需先选择 schema 才能加载表（PostgreSQL / ClickHouse 等）
     */
    public boolean requiresSchemaSelection(Long datasourceId) {
        DatasourceEntity ds = datasourceMapper.selectById(datasourceId);
        if (ds == null || ds.getType() == null) {
            return false;
        }
        String type = ds.getType().toLowerCase();
        return type.contains("postgres") || type.contains("clickhouse");
    }

    /**
     * 列出数据源下所有 schema（去重排序）
     */
    public List<String> listSchemas(Long datasourceId) {
        if (datasourceId == null || !requiresSchemaSelection(datasourceId)) {
            return List.of();
        }
        Set<String> schemas = new TreeSet<>();
        for (TableMetadataEntity meta : tableMetadataMapper.selectByDatasourceId(datasourceId)) {
            if (meta.getSchemaName() != null && !meta.getSchemaName().isBlank()) {
                schemas.add(meta.getSchemaName());
            }
        }
        return new ArrayList<>(schemas);
    }

    /**
     * 列出数据源+schema 下的表名
     */
    public List<String> listTables(Long datasourceId, String schemaName) {
        if (datasourceId == null) {
            return List.of();
        }
        boolean requiresSchema = requiresSchemaSelection(datasourceId);
        if (requiresSchema && (schemaName == null || schemaName.isBlank())) {
            return List.of();
        }
        List<TableMetadataEntity> list = requiresSchema
                ? tableMetadataMapper.selectByDatasourceAndSchema(datasourceId, schemaName)
                : tableMetadataMapper.selectByDatasourceId(datasourceId);
        Set<String> tables = new LinkedHashSet<>();
        for (TableMetadataEntity meta : list) {
            if (requiresSchema) {
                tables.add(buildFullTableName(meta.getSchemaName(), meta.getTableName()));
            } else {
                tables.add(meta.getTableName());
            }
        }
        return new ArrayList<>(tables);
    }

    /**
     * 列出指定表的列名
     */
    public List<String> listColumns(Long datasourceId, String schemaName, String tableName) {
        if (datasourceId == null || tableName == null || tableName.isBlank()) {
            return List.of();
        }
        boolean requiresSchema = requiresSchemaSelection(datasourceId);
        String schema = schemaName;
        String simpleTable = tableName;
        if (tableName.contains(".")) {
            String[] parts = tableName.split("\\.", 2);
            schema = parts[0];
            simpleTable = parts[1];
        }
        if (requiresSchema && (schema == null || schema.isBlank())) {
            return List.of();
        }
        if (schema == null || schema.isBlank()) {
            return tableMetadataMapper.selectByDatasourceAndTableName(datasourceId, simpleTable)
                    .map(meta -> parseColumnNames(meta.getColumnsJson()))
                    .orElse(List.of());
        }
        return tableMetadataMapper.selectByUniqueKey(datasourceId, schema, simpleTable)
                .map(meta -> parseColumnNames(meta.getColumnsJson()))
                .orElse(List.of());
    }

    private List<String> parseColumnNames(String columnsJson) {
        if (columnsJson == null || columnsJson.isBlank()) {
            return List.of();
        }
        try {
            List<Map<String, Object>> columns = objectMapper.readValue(columnsJson,
                    new TypeReference<List<Map<String, Object>>>() {});
            List<String> names = new ArrayList<>();
            if (columns != null) {
                for (Map<String, Object> col : columns) {
                    Object name = col.get("name");
                    if (name != null) {
                        names.add(name.toString());
                    }
                }
            }
            return names;
        } catch (Exception e) {
            return List.of();
        }
    }

    private String buildFullTableName(String schemaName, String tableName) {
        if (schemaName != null && !schemaName.isBlank() && tableName != null && !tableName.contains(".")) {
            return schemaName + "." + tableName;
        }
        return tableName != null ? tableName : "";
    }
}
