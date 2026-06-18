package com.wateryes.sqllineage.infrastructure.json;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.wateryes.sqllineage.domain.excel.model.SqlGenerateConfig;
import com.wateryes.sqllineage.domain.json.model.JsonImportResult;
import com.wateryes.sqllineage.domain.json.model.JsonParseConfig;
import com.wateryes.sqllineage.domain.json.model.JsonPathNode;
import com.wateryes.sqllineage.domain.json.model.JsonStructureResult;
import com.wateryes.sqllineage.domain.json.port.JsonParserPort;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Service;

import java.io.IOException;
import java.io.InputStream;
import java.time.LocalDate;
import java.time.format.DateTimeFormatter;
import java.time.format.DateTimeParseException;
import java.util.*;

/**
 * Jackson 实现的 JSON 解析器
 * <p>
 * 提供两种解析模式：
 * <ul>
 *   <li><b>SQL 提取模式</b>：提取数组中指定字段的完整 SQL 文本（如 json 中某个 key 的值为完整 SQL 语句）</li>
 *   <li><b>数据转 SQL 模式</b>：将 JSON 对象数组逐行转为 INSERT SQL（默认）</li>
 * </ul>
 * <p>
 * 使用 Jackson Tree Model（JsonNode）避免绑定具体 POJO，支持任意结构。
 *
 * @author wateryes
 */
@Service
public class JacksonJsonParser implements JsonParserPort {

    private static final Logger log = LoggerFactory.getLogger(JacksonJsonParser.class);

    private final ObjectMapper objectMapper;

    /** 预览行数 */
    private static final int PREVIEW_LIMIT = 3;

    /** 支持的日期格式列表 */
    private static final List<DateTimeFormatter> DATE_FORMATTERS = List.of(
            DateTimeFormatter.ISO_LOCAL_DATE,
            DateTimeFormatter.ofPattern("yyyy/MM/dd"),
            DateTimeFormatter.ofPattern("yyyy-MM-dd"),
            DateTimeFormatter.ofPattern("yyyyMMdd")
    );

    public JacksonJsonParser(ObjectMapper objectMapper) {
        this.objectMapper = objectMapper;
    }

    // ==================== 结构发现 ====================

    @Override
    public JsonStructureResult discoverStructure(InputStream inputStream, String fileName) {
        JsonNode root = parseInputStream(inputStream);

        // 展平的叶子数组路径
        List<JsonPathNode> flatPaths = new ArrayList<>();

        // 构建树形结构
        JsonPathNode tree = buildPathTree(root, "$", "根", 1, flatPaths);

        // 为每个叶子数组生成预览
        for (JsonPathNode path : flatPaths) {
            if ("ARRAY".equals(path.getType()) && path.isSelectable()) {
                fillPreviewData(root, path);
            }
        }

        int totalSelectable = (int) flatPaths.stream().filter(JsonPathNode::isSelectable).count();

        return JsonStructureResult.builder()
                .fileName(fileName)
                .fileSize(0) // 调用方自行设置
                .structureTree(tree)
                .paths(flatPaths)
                .totalSelectable(totalSelectable)
                .build();
    }

    /**
     * 递归构建 JSON 路径树
     */
    private JsonPathNode buildPathTree(JsonNode node, String path, String label,
                                        int level, List<JsonPathNode> flatList) {
        JsonPathNode.JsonPathNodeBuilder builder = JsonPathNode.builder()
                .path(path)
                .label(label)
                .level(level);

        if (node.isArray()) {
            builder.key(extractLastKey(path));
            builder.type("ARRAY");

            if (node.size() > 0) {
                JsonNode first = node.get(0);

                if (first.isObject()) {
                    // 对象数组 → 数据转 SQL 模式
                    builder.itemCount(node.size());
                    builder.selectable(true);
                    builder.elementType("OBJECT");

                    // 提取字段名
                    Set<String> keys = new LinkedHashSet<>();
                    int sampleCount = Math.min(PREVIEW_LIMIT, node.size());
                    for (int i = 0; i < sampleCount; i++) {
                        JsonNode element = node.get(i);
                        if (element.isObject()) {
                            element.fieldNames().forEachRemaining(keys::add);
                        }
                    }
                    builder.sampleKeys(new ArrayList<>(keys));

                    flatList.add(builder.build());

                    // 递归检查对象内部是否还有子数组
                    List<JsonPathNode> children = new ArrayList<>();
                    first.fieldNames().forEachRemaining(fieldName -> {
                        JsonNode childNode = first.get(fieldName);
                        String childPath = path + "." + fieldName;
                        String childLabel = fieldName + ": " + typeLabel(childNode);
                        if (childNode.isArray() || childNode.isObject()) {
                            JsonPathNode child = buildPathTree(childNode, childPath,
                                    childLabel, level + 1, flatList);
                            children.add(child);
                        }
                    });
                    if (!children.isEmpty()) {
                        builder.children(children);
                    }

                } else if (first.isTextual()) {
                    // 字符串数组 → SQL 提取模式（每个元素是完整 SQL 文本）
                    builder.itemCount(node.size());
                    builder.selectable(true);
                    builder.elementType("STRING");

                    // 从前 3 个元素提取预览
                    List<String> samples = new ArrayList<>();
                    int sampleCount = Math.min(PREVIEW_LIMIT, node.size());
                    for (int i = 0; i < sampleCount; i++) {
                        samples.add(node.get(i).asText());
                    }
                    builder.sampleKeys(samples);

                    flatList.add(builder.build());

                } else {
                    // 其他类型数组，不可选
                    builder.selectable(false);
                    builder.elementType("VALUE");
                    builder.itemCount(node.size());
                }
            } else {
                builder.selectable(false);
            }

            return builder.build();

        } else if (node.isObject()) {
            builder.key(extractLastKey(path));
            builder.type("OBJECT");
            builder.selectable(false);

            List<JsonPathNode> children = new ArrayList<>();
            node.fieldNames().forEachRemaining(fieldName -> {
                JsonNode childNode = node.get(fieldName);
                if (childNode == null || childNode.isNull()
                        || (childNode.isValueNode() && !childNode.isArray())) {
                    return;
                }
                String childPath = path.equals("$") ? "$." + fieldName : path + "." + fieldName;
                String childLabel = fieldName + ": " + typeLabel(childNode);
                JsonPathNode child = buildPathTree(childNode, childPath,
                        childLabel, level + 1, flatList);
                children.add(child);
            });
            builder.children(children);
            return builder.build();

        } else {
            return JsonPathNode.builder()
                    .key(extractLastKey(path))
                    .path(path)
                    .label(label)
                    .type("VALUE")
                    .level(level)
                    .selectable(false)
                    .build();
        }
    }

    /**
     * 为路径节点填充预览数据
     */
    private void fillPreviewData(JsonNode root, JsonPathNode path) {
        JsonNode arr = resolveJsonPath(root, path.getPath());
        if (arr == null || !arr.isArray()) {
            return;
        }

        if ("STRING".equals(path.getElementType())) {
            // 字符串数组预览：展示前 3 条 SQL 的前 80 字符
            int limit = Math.min(PREVIEW_LIMIT, arr.size());
            List<Map<String, String>> previews = new ArrayList<>();
            for (int i = 0; i < limit; i++) {
                Map<String, String> row = new LinkedHashMap<>();
                String sql = arr.get(i).asText();
                row.put("SQL 预览", sql.length() > 80 ? sql.substring(0, 80) + "..." : sql);
                previews.add(row);
            }
            path.setPreviewRows(previews);
            path.setSampleKeys(List.of("SQL 预览"));
            return;
        }

        // 对象数组预览：取前 3 行
        List<String> keys = path.getSampleKeys();
        if (keys == null || keys.isEmpty()) {
            return;
        }

        int limit = Math.min(PREVIEW_LIMIT, arr.size());
        List<Map<String, String>> previews = new ArrayList<>();
        for (int i = 0; i < limit; i++) {
            JsonNode obj = arr.get(i);
            if (!obj.isObject()) {
                continue;
            }
            Map<String, String> row = new LinkedHashMap<>();
            for (String key : keys) {
                JsonNode val = obj.get(key);
                if (val != null && !val.isNull()) {
                    row.put(key, val.asText());
                } else {
                    row.put(key, "");
                }
            }
            previews.add(row);
        }
        path.setPreviewRows(previews);
    }

    // ==================== 解析 & SQL 生成 ====================

    @Override
    public JsonImportResult parseAndGenerateSql(InputStream inputStream,
                                                 JsonParseConfig parseConfig,
                                                 SqlGenerateConfig sqlConfig) {
        JsonNode root = parseInputStream(inputStream);

        String jsonPath = parseConfig.getJsonPath();
        JsonNode targetArray = resolveJsonPath(root, jsonPath);
        if (targetArray == null) {
            throw new IllegalArgumentException("JSON Path 未找到: " + jsonPath);
        }
        if (!targetArray.isArray()) {
            throw new IllegalArgumentException("JSON Path 指向的不是数组: " + jsonPath);
        }

        // SQL 提取模式：从指定字段提取完整 SQL 文本
        if (parseConfig.isExtractMode()) {
            return extractSqlFromField(targetArray, parseConfig.getSqlTextField(), jsonPath);
        }

        // 字符串数组模式：每个元素直接作为完整 SQL 文本
        if (targetArray.size() > 0 && targetArray.get(0).isTextual()) {
            return extractStringSqls(targetArray, jsonPath);
        }

        // 默认模式：数据行转 INSERT SQL
        return generateInsertSqls(targetArray, parseConfig, sqlConfig, jsonPath);
    }

    /**
     * SQL 提取模式：从对象数组中提取指定字段的完整 SQL 文本
     * <p>
     * 适用于 [{ "id": 1, "sql": "SELECT * FROM a;", ... }, ...] 格式，
     * 提取每条记录的 sqlTextField 字段值作为完整的 SQL 语句。
     */
    private JsonImportResult extractSqlFromField(JsonNode targetArray, String sqlTextField, String jsonPath) {
        List<String> errors = new ArrayList<>();
        List<String> sqlStatements = new ArrayList<>();
        List<Map<String, String>> records = new ArrayList<>();

        for (int i = 0; i < targetArray.size(); i++) {
            JsonNode element = targetArray.get(i);
            if (!element.isObject()) {
                errors.add("第 " + (i + 1) + " 条：元素不是对象类型，已跳过");
                continue;
            }

            JsonNode sqlNode = element.get(sqlTextField);
            if (sqlNode == null || sqlNode.isNull()) {
                errors.add("第 " + (i + 1) + " 条：字段 '" + sqlTextField + "' 不存在或为空，已跳过");
                continue;
            }

            String sqlText = sqlNode.asText().trim();
            if (sqlText.isEmpty()) {
                errors.add("第 " + (i + 1) + " 条：SQL 文本为空，已跳过");
                continue;
            }

            // 记录基本信息用于预览
            Map<String, String> record = new LinkedHashMap<>();
            record.put("index", String.valueOf(i + 1));
            record.put("sqlText", sqlText.length() > 100 ? sqlText.substring(0, 100) + "..." : sqlText);
            records.add(record);

            sqlStatements.add(sqlText);
        }

        return JsonImportResult.builder()
                .totalRows(sqlStatements.size())
                .records(records)
                .sqlStatements(sqlStatements)
                .errors(errors)
                .selectedPath(jsonPath)
                .build();
    }

    /**
     * 字符串数组模式：每个字符串元素直接作为完整 SQL 文本
     * <p>
     * 适用于 ["SELECT * FROM a;", "INSERT INTO b ...", ...] 格式。
     */
    private JsonImportResult extractStringSqls(JsonNode targetArray, String jsonPath) {
        List<String> errors = new ArrayList<>();
        List<String> sqlStatements = new ArrayList<>();
        List<Map<String, String>> records = new ArrayList<>();

        for (int i = 0; i < targetArray.size(); i++) {
            JsonNode element = targetArray.get(i);
            if (!element.isTextual()) {
                errors.add("第 " + (i + 1) + " 条：元素不是字符串类型，已跳过");
                continue;
            }

            String sqlText = element.asText().trim();
            if (sqlText.isEmpty()) {
                errors.add("第 " + (i + 1) + " 条：SQL 文本为空，已跳过");
                continue;
            }

            Map<String, String> record = new LinkedHashMap<>();
            record.put("index", String.valueOf(i + 1));
            record.put("sqlText", sqlText.length() > 100 ? sqlText.substring(0, 100) + "..." : sqlText);
            records.add(record);

            sqlStatements.add(sqlText);
        }

        return JsonImportResult.builder()
                .totalRows(sqlStatements.size())
                .records(records)
                .sqlStatements(sqlStatements)
                .errors(errors)
                .selectedPath(jsonPath)
                .build();
    }

    /**
     * 数据转 SQL 模式：将 JSON 对象数组转为 INSERT SQL
     */
    private JsonImportResult generateInsertSqls(JsonNode targetArray,
                                                 JsonParseConfig parseConfig,
                                                 SqlGenerateConfig sqlConfig,
                                                 String jsonPath) {
        Map<String, String> columnMapping = parseConfig.getColumnMapping();
        if (columnMapping == null) {
            columnMapping = Map.of();
        }
        Map<String, String> effectiveMapping = columnMapping;

        List<String> errors = new ArrayList<>();
        List<String> sqlStatements = new ArrayList<>();
        List<Map<String, String>> records = new ArrayList<>();

        for (int i = 0; i < targetArray.size(); i++) {
            JsonNode element = targetArray.get(i);
            if (!element.isObject()) {
                errors.add("第 " + (i + 1) + " 条：元素不是对象类型，已跳过");
                continue;
            }

            Map<String, String> record = new LinkedHashMap<>();
            element.fieldNames().forEachRemaining(fieldName -> {
                String columnName = effectiveMapping.getOrDefault(fieldName, fieldName);
                JsonNode value = element.get(fieldName);
                if (value != null && !value.isNull()) {
                    record.put(columnName, value.asText());
                } else {
                    record.put(columnName, null);
                }
            });

            records.add(record);

            String sql = buildParameterizedInsertSql(record, sqlConfig, errors, i);
            if (sql != null) {
                sqlStatements.add(sql);
            }
        }

        return JsonImportResult.builder()
                .totalRows(sqlStatements.size())
                .records(records)
                .sqlStatements(sqlStatements)
                .errors(errors)
                .selectedPath(jsonPath)
                .build();
    }

    // ==================== SQL 构建 ====================

    /**
     * 使用参数化占位符风格构建 INSERT SQL
     */
    private String buildParameterizedInsertSql(Map<String, String> record,
                                                SqlGenerateConfig config,
                                                List<String> errors,
                                                int rowIndex) {
        String tableName = config.getTableName();
        if (tableName == null || tableName.isBlank()) {
            errors.add("第 " + (rowIndex + 1) + " 条：表名未配置");
            return null;
        }

        List<String> columns = new ArrayList<>();
        List<String> values = new ArrayList<>();

        for (Map.Entry<String, String> entry : record.entrySet()) {
            String column = entry.getKey();
            String value = entry.getValue();

            if (value == null || value.isBlank()) {
                if (config.isIgnoreNull()) {
                    continue;
                }
                columns.add(column);
                values.add("NULL");
                continue;
            }

            columns.add(column);
            String trimmedValue = value.trim();

            if (trimmedValue.matches("\\d+")) {
                values.add(trimmedValue);
            } else if (trimmedValue.matches("\\d+\\.\\d+")) {
                values.add(trimmedValue);
            } else if (isDateString(trimmedValue)) {
                String normalized = normalizeDate(trimmedValue);
                if (normalized != null) {
                    values.add("'" + normalized + "'");
                } else {
                    values.add("'" + escapeSqlString(trimmedValue) + "'");
                }
            } else {
                values.add("'" + escapeSqlString(trimmedValue) + "'");
            }
        }

        if (columns.isEmpty()) {
            return null;
        }

        String cols = String.join(", ", columns);
        String vals = String.join(", ", values);
        return "INSERT INTO " + tableName + " (" + cols + ") VALUES (" + vals + ");";
    }

    private String escapeSqlString(String value) {
        if (value == null) {
            return null;
        }
        return value.replace("'", "''");
    }

    private boolean isDateString(String value) {
        return value.matches("\\d{4}[-/]\\d{1,2}[-/]\\d{1,2}");
    }

    private String normalizeDate(String value) {
        String normalized = value.replace("/", "-");
        for (DateTimeFormatter formatter : DATE_FORMATTERS) {
            try {
                LocalDate.parse(normalized, formatter);
                return normalized;
            } catch (DateTimeParseException ignored) {
            }
        }
        return null;
    }

    // ==================== JSON 工具方法 ====================

    private JsonNode parseInputStream(InputStream inputStream) {
        try {
            return objectMapper.readTree(inputStream);
        } catch (IOException e) {
            throw new IllegalArgumentException("JSON 解析失败: " + e.getMessage(), e);
        }
    }

    private JsonNode resolveJsonPath(JsonNode root, String jsonPath) {
        if (jsonPath == null || jsonPath.isBlank() || "$".equals(jsonPath)) {
            return root;
        }
        String pathBody = jsonPath.startsWith("$.") ? jsonPath.substring(2) : jsonPath;
        String[] parts = pathBody.split("\\.");

        JsonNode current = root;
        for (String part : parts) {
            if (current == null) {
                return null;
            }
            current = current.get(part);
        }
        return current;
    }

    private String extractLastKey(String path) {
        if (path == null || "$".equals(path)) {
            return "$";
        }
        int dotIndex = path.lastIndexOf('.');
        return dotIndex >= 0 ? path.substring(dotIndex + 1) : path;
    }

    private String typeLabel(JsonNode node) {
        if (node == null) {
            return "null";
        }
        if (node.isArray()) {
            return "Array[" + node.size() + "]";
        }
        if (node.isObject()) {
            int fieldCount = 0;
            Iterator<String> fields = node.fieldNames();
            while (fields.hasNext()) {
                fields.next();
                fieldCount++;
            }
            return "Object(" + fieldCount + ")";
        }
        if (node.isTextual()) {
            return "String";
        }
        if (node.isNumber()) {
            return "Number";
        }
        if (node.isBoolean()) {
            return "Boolean";
        }
        return node.getNodeType().name();
    }
}
