package com.wateryes.sqllineage.application.metadata;

import com.wateryes.sqllineage.domain.lineage.model.ColumnInfo;
import com.wateryes.sqllineage.domain.lineage.model.TableSchema;
import com.wateryes.sqllineage.infrastructure.persistence.entity.IngestedTableEntity;
import com.wateryes.sqllineage.infrastructure.persistence.entity.LineageTableNodeEntity;
import com.wateryes.sqllineage.infrastructure.persistence.mapper.IngestedTableMapper;
import com.wateryes.sqllineage.infrastructure.persistence.mapper.LineageTableNodeMapper;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Service;

import java.util.*;
import java.util.regex.Matcher;
import java.util.regex.Pattern;
import java.util.stream.Collectors;

/**
 * 元数据管理服务
 * <p>
 * 职责：
 * 1. 管理基线元数据（IngestedTable）的导入/查询
 * 2. 从 SQL 文本中提取表名
 * 3. 构建 AI 上下文：从基线元数据 + 历史分析结果中组装 TableSchema 列表
 *
 * @author wateryes
 */
@Service
public class MetadataUseCase {

    private static final Logger log = LoggerFactory.getLogger(MetadataUseCase.class);

    /** SQL 表名匹配模式：FROM/JOIN/INTO/UPDATE/TABLE 后的标识符 */
    private static final Pattern TABLE_NAME_PATTERN = Pattern.compile(
            "(?:FROM|JOIN|INTO|UPDATE|TABLE\\s+IF\\s+NOT\\s+EXISTS|TABLE)\\s+[`\"']?([\\w.]+)[`\"']?",
            Pattern.CASE_INSENSITIVE);

    /** MERGE INTO pattern */
    private static final Pattern MERGE_PATTERN = Pattern.compile(
            "MERGE\\s+INTO\\s+[`\"']?([\\w.]+)[`\"']?",
            Pattern.CASE_INSENSITIVE);

    @Autowired
    private IngestedTableMapper ingestedTableMapper;

    @Autowired
    private LineageTableNodeMapper tableNodeMapper;

    /**
     * 从 SQL 文本中提取涉及的所有表名
     */
    public Set<String> extractTableNames(String sqlText) {
        if (sqlText == null || sqlText.isBlank()) {
            return Collections.emptySet();
        }

        Set<String> tables = new HashSet<>();

        Matcher matcher = TABLE_NAME_PATTERN.matcher(sqlText);
        while (matcher.find()) {
            String table = matcher.group(1).trim();
            if (!table.isEmpty()) {
                tables.add(table);
            }
        }

        Matcher mergeMatcher = MERGE_PATTERN.matcher(sqlText);
        while (mergeMatcher.find()) {
            String table = mergeMatcher.group(1).trim();
            if (!table.isEmpty()) {
                tables.add(table);
            }
        }

        // 去除子查询别名等常见误匹配（纯 AS / ON / WHERE 后的标识符）
        tables.removeIf(t -> t.equalsIgnoreCase("AS")
                || t.equalsIgnoreCase("ON")
                || t.equalsIgnoreCase("WHERE")
                || t.equalsIgnoreCase("AND")
                || t.equalsIgnoreCase("OR")
                || t.equalsIgnoreCase("NULL")
                || t.matches("^\\d+$"));
        // 去除 CTE 名称（大写 + 括号前）
        tables.removeIf(t -> t.length() <= 2 && t.equals(t.toUpperCase()));

        return tables;
    }

    /**
     * 构建 AI 上下文所需的所有表模式信息
     * <p>
     * 查询来源（按优先级）：
     * 1. IngestedTable（基线元数据）
     * 2. LineageTableNode（历史分析结果，按创建时间倒序取最新）
     */
    public List<TableSchema> buildContextForTables(Set<String> tableNames) {
        if (tableNames == null || tableNames.isEmpty()) {
            return Collections.emptyList();
        }

        Map<String, TableSchema> schemaMap = new LinkedHashMap<>();

        for (String tableName : tableNames) {
            // 尝试从基线元数据获取
            List<IngestedTableEntity> ingested = ingestedTableMapper.selectByTableName(tableName);
            if (!ingested.isEmpty()) {
                IngestedTableEntity latest = ingested.get(0);
                schemaMap.put(tableName, buildFromIngested(latest));
                continue;
            }

            // 尝试从历史分析结果获取
            Optional<LineageTableNodeEntity> optNode = tableNodeMapper.selectTopByTableNameOrderByCreatedAtDesc(tableName);
            if (optNode.isPresent()) {
                LineageTableNodeEntity node = optNode.get();
                List<ColumnInfo> cols = parseColumnsFromNode(node.getColumns());
                schemaMap.put(tableName, TableSchema.builder()
                        .tableName(node.getTableName())
                        .columns(cols)
                        .build());
            }
        }

        List<TableSchema> result = new ArrayList<>(schemaMap.values());
        log.info("为 {} 张表构建了上下文 Schema: {}", result.size(),
                result.stream().map(TableSchema::getTableName).collect(Collectors.joining(", ")));
        return result;
    }

    /**
     * 从 IngestionTable 实体构建 TableSchema
     */
    private TableSchema buildFromIngested(IngestedTableEntity ingested) {
        List<ColumnInfo> columns = parseColumnsFromJson(ingested.getColumns());
        return TableSchema.builder()
                .tableName(ingested.getTableName())
                .columns(columns)
                .build();
    }

    /**
     * 解析节点 columns 字段（逗号分隔的列名列表）为 ColumnInfo
     */
    private List<ColumnInfo> parseColumnsFromNode(String columnsStr) {
        if (columnsStr == null || columnsStr.isBlank()) return Collections.emptyList();
        return Arrays.stream(columnsStr.split(","))
                .map(String::trim)
                .filter(s -> !s.isEmpty())
                .map(name -> ColumnInfo.builder().columnName(name).build())
                .toList();
    }

    /**
     * 解析基线元数据的 JSON columns 字段
     * JSON 格式：[{"name":"a","type":"int","comment":"..."}, ...]
     * 也兼容逗号分隔的列名列表
     */
    private List<ColumnInfo> parseColumnsFromJson(String columnsJson) {
        if (columnsJson == null || columnsJson.isBlank()) return Collections.emptyList();

        // 尝试 JSON 解析
        String trimmed = columnsJson.trim();
        if (trimmed.startsWith("[")) {
            try {
                com.fasterxml.jackson.databind.ObjectMapper mapper = new com.fasterxml.jackson.databind.ObjectMapper();
                var list = mapper.readValue(trimmed,
                        new com.fasterxml.jackson.core.type.TypeReference<List<Map<String, Object>>>() {});
                return list.stream()
                        .map(m -> ColumnInfo.builder()
                                .columnName(m.getOrDefault("name", "").toString())
                                .dataType(m.getOrDefault("type", "").toString())
                                .comment(m.getOrDefault("comment", "").toString())
                                .build())
                        .filter(c -> !c.getColumnName().isBlank())
                        .toList();
            } catch (Exception e) {
                log.warn("解析 columns JSON 失败，尝试逗号分隔: {}", e.getMessage());
            }
        }

        // 兼容逗号分隔格式
        return parseColumnsFromNode(trimmed);
    }

    /**
     * 构建 AI Prompt 上下文字符串
     */
    public String buildContextPrompt(List<TableSchema> schemas) {
        if (schemas == null || schemas.isEmpty()) {
            return "";
        }

        StringBuilder sb = new StringBuilder("\n\n已知的表结构信息（供参考）：\n");
        for (TableSchema schema : schemas) {
            sb.append("- ").append(schema.getTableName()).append("(");
            if (schema.getColumns() != null && !schema.getColumns().isEmpty()) {
                sb.append(schema.getColumns().stream()
                        .map(c -> {
                            StringBuilder col = new StringBuilder(c.getColumnName());
                            if (c.getDataType() != null && !c.getDataType().isBlank()) {
                                col.append(" ").append(c.getDataType());
                            }
                            return col.toString();
                        })
                        .collect(Collectors.joining(", ")));
            }
            sb.append(")\n");
        }
        return sb.toString();
    }

    /**
     * 获取所有基线元数据
     */
    public List<IngestedTableEntity> listAll() {
        return ingestedTableMapper.selectList(null);
    }

    /**
     * 保存/更新基线元数据（按表名 upsert）
     */
    public IngestedTableEntity saveOrUpdate(IngestedTableEntity table) {
        // 如果同一表名已存在，更新它
        Optional<IngestedTableEntity> existingOpt = ingestedTableMapper.selectTopByTableNameOrderByUpdatedAtDesc(table.getTableName());
        if (existingOpt.isPresent()) {
            IngestedTableEntity old = existingOpt.get();
            if (table.getAlias() != null) old.setAlias(table.getAlias());
            if (table.getTableType() != null) old.setTableType(table.getTableType());
            if (table.getColumns() != null) old.setColumns(table.getColumns());
            if (table.getSchemaName() != null) old.setSchemaName(table.getSchemaName());
            if (table.getSource() != null) old.setSource(table.getSource());
            ingestedTableMapper.updateById(old);
            return old;
        }
        ingestedTableMapper.insert(table);
        return table;
    }

    /**
     * 删除基线元数据
     */
    public void deleteById(Long id) {
        ingestedTableMapper.deleteById(id);
    }
}
