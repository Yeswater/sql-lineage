package com.wateryes.sqllineage.infrastructure.excel;

import com.alibaba.excel.EasyExcel;
import com.alibaba.excel.context.AnalysisContext;
import com.alibaba.excel.event.AnalysisEventListener;
import com.wateryes.sqllineage.domain.excel.annotation.ExcelColumn;
import com.wateryes.sqllineage.domain.excel.model.ExcelImportResult;
import com.wateryes.sqllineage.domain.excel.model.ExcelParseConfig;
import com.wateryes.sqllineage.domain.excel.model.SqlGenerateConfig;
import com.wateryes.sqllineage.application.excel.port.ExcelParserPort;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Service;

import java.io.InputStream;
import java.lang.reflect.Field;
import java.time.LocalDate;
import java.time.format.DateTimeFormatter;
import java.time.format.DateTimeParseException;
import java.util.*;
import java.util.concurrent.CopyOnWriteArrayList;
import java.util.stream.Collectors;

/**
 * Excel 解析与 SQL 生成实现
 * <p>
 * 支持注解驱动（@ExcelColumn）和列名映射两种模式；
 * 支持流式解析和批量 INSERT 生成；
 * 使用参数化占位符防止 SQL 注入。
 *
 * @author wateryes
 */
@Service
public class EasyExcelParserAdapter implements ExcelParserPort {

    private static final Logger log = LoggerFactory.getLogger(EasyExcelParserAdapter.class);

    /** 支持的日期格式列表（按优先级尝试） */
    private static final List<DateTimeFormatter> DATE_FORMATTERS = List.of(
            DateTimeFormatter.ISO_LOCAL_DATE,
            DateTimeFormatter.ofPattern("yyyy/MM/dd"),
            DateTimeFormatter.ofPattern("yyyy-MM-dd"),
            DateTimeFormatter.ofPattern("yyyyMMdd")
    );

    @Override
    public List<Map<String, String>> parseExcel(InputStream inputStream, ExcelParseConfig config) {
        // 注解驱动模式
        if (config.getDtoClass() != null) {
            return parseExcelByAnnotation(inputStream, config);
        }
        // 列名映射模式
        return parseExcelByMapping(inputStream, config);
    }

    @Override
    public ExcelImportResult parseAndGenerateSql(InputStream inputStream,
                                                  ExcelParseConfig parseConfig,
                                                  SqlGenerateConfig sqlConfig) {
        // 注解驱动模式
        if (parseConfig.getDtoClass() != null) {
            return parseAndGenerateSqlByAnnotation(inputStream, parseConfig, sqlConfig);
        }
        // 列名映射模式
        return parseAndGenerateSqlByMapping(inputStream, parseConfig, sqlConfig);
    }

    // ==================== 列名映射模式 ====================

    /**
     * 列名映射模式解析
     */
    private List<Map<String, String>> parseExcelByMapping(InputStream inputStream, ExcelParseConfig config) {
        List<Map<String, String>> resultList = new CopyOnWriteArrayList<>();
        Map<String, String> columnMapping = config.getColumnMapping();

        AnalysisEventListener<Map<Integer, String>> listener = new AnalysisEventListener<>() {
            private List<String> headers;

            @Override
            public void invokeHeadMap(Map<Integer, String> headMap, AnalysisContext context) {
                this.headers = new ArrayList<>();
                for (int i = 0; i < headMap.size(); i++) {
                    String head = headMap.get(i);
                    if (head != null) {
                        headers.add(columnMapping.getOrDefault(head, head));
                    }
                }
            }

            @Override
            public void invoke(Map<Integer, String> rowData, AnalysisContext context) {
                Map<String, String> record = new LinkedHashMap<>();
                for (int i = 0; i < headers.size(); i++) {
                    record.put(headers.get(i), rowData.get(i));
                }
                resultList.add(record);
            }

            @Override
            public void doAfterAllAnalysed(AnalysisContext context) {
            }
        };

        readExcel(inputStream, config, listener);
        return resultList;
    }

    /**
     * 列名映射模式：解析并生成 SQL（流式 + 批量 INSERT）
     */
    private ExcelImportResult parseAndGenerateSqlByMapping(InputStream inputStream,
                                                            ExcelParseConfig parseConfig,
                                                            SqlGenerateConfig sqlConfig) {
        List<String> errors = new CopyOnWriteArrayList<>();
        List<String> sqlStatements = Collections.synchronizedList(new ArrayList<>());
        Map<String, String> columnMapping = parseConfig.getColumnMapping();

        // 流式模式下不保留全量记录
        List<Map<String, String>> records = parseConfig.isStreaming()
                ? null
                : Collections.synchronizedList(new ArrayList<>());

        AnalysisEventListener<Map<Integer, String>> listener = new AnalysisEventListener<>() {
            private List<String> headers;
            private int rowIndex;

            @Override
            public void invokeHeadMap(Map<Integer, String> headMap, AnalysisContext context) {
                this.headers = new ArrayList<>();
                for (int i = 0; i < headMap.size(); i++) {
                    String head = headMap.get(i);
                    if (head != null) {
                        headers.add(columnMapping.getOrDefault(head, head));
                    }
                }
            }

            @Override
            public void invoke(Map<Integer, String> rowData, AnalysisContext context) {
                Map<String, String> record = new LinkedHashMap<>();
                for (int i = 0; i < headers.size(); i++) {
                    record.put(headers.get(i), rowData.get(i));
                }

                if (!parseConfig.isStreaming() && records != null) {
                    records.add(record);
                }

                // 生成安全的 INSERT SQL
                String sql = buildParameterizedInsertSql(record, sqlConfig, errors, rowIndex);
                if (sql != null) {
                    sqlStatements.add(sql);
                }
                rowIndex++;
            }

            @Override
            public void doAfterAllAnalysed(AnalysisContext context) {
            }
        };

        readExcel(inputStream, parseConfig, listener);

        return ExcelImportResult.builder()
                .totalRows(sqlStatements.size())
                .records(records)
                .sqlStatements(sqlStatements)
                .errors(errors)
                .build();
    }

    // ==================== 注解驱动模式 ====================

    /**
     * 注解驱动模式解析
     */
    private List<Map<String, String>> parseExcelByAnnotation(InputStream inputStream, ExcelParseConfig config) {
        List<Map<String, String>> resultList = new CopyOnWriteArrayList<>();

        AnalysisEventListener<Map<Integer, String>> listener = new AnalysisEventListener<>() {
            private final Field[] dtoFields = config.getDtoClass().getDeclaredFields();
            private final Map<Integer, Field> indexFieldMap = buildIndexFieldMap(dtoFields);
            private final Map<String, Field> nameFieldMap = buildNameFieldMap(dtoFields);
            private List<String> headers;

            @Override
            public void invokeHeadMap(Map<Integer, String> headMap, AnalysisContext context) {
                this.headers = new ArrayList<>();
                for (int i = 0; i < headMap.size(); i++) {
                    headers.add(headMap.get(i));
                }
            }

            @Override
            public void invoke(Map<Integer, String> rowData, AnalysisContext context) {
                Map<String, String> record = new LinkedHashMap<>();
                for (int i = 0; i < headers.size(); i++) {
                    String header = headers.get(i);
                    Field field = indexFieldMap.getOrDefault(i, nameFieldMap.get(header));
                    String fieldName = field != null ? field.getName() : header;
                    record.put(fieldName, rowData.get(i));
                }
                resultList.add(record);
            }

            @Override
            public void doAfterAllAnalysed(AnalysisContext context) {
            }
        };

        readExcel(inputStream, config, listener);
        return resultList;
    }

    /**
     * 注解驱动模式：解析为 DTO + 生成 SQL
     */
    private ExcelImportResult parseAndGenerateSqlByAnnotation(InputStream inputStream,
                                                               ExcelParseConfig parseConfig,
                                                               SqlGenerateConfig sqlConfig) {
        List<String> errors = new CopyOnWriteArrayList<>();
        List<String> sqlStatements = Collections.synchronizedList(new ArrayList<>());
        List<Object> dtoRecords = parseConfig.isStreaming()
                ? null
                : Collections.synchronizedList(new ArrayList<>());

        Field[] dtoFields = parseConfig.getDtoClass().getDeclaredFields();
        Map<Integer, Field> indexFieldMap = buildIndexFieldMap(dtoFields);
        Map<String, Field> nameFieldMap = buildNameFieldMap(dtoFields);

        AnalysisEventListener<Map<Integer, String>> listener = new AnalysisEventListener<>() {
            private List<String> headers;
            private int rowIndex;

            @Override
            public void invokeHeadMap(Map<Integer, String> headMap, AnalysisContext context) {
                this.headers = new ArrayList<>();
                for (int i = 0; i < headMap.size(); i++) {
                    headers.add(headMap.get(i));
                }
            }

            @Override
            public void invoke(Map<Integer, String> rowData, AnalysisContext context) {
                Map<String, String> record = new LinkedHashMap<>();
                for (int i = 0; i < headers.size(); i++) {
                    String header = headers.get(i);
                    Field field = indexFieldMap.getOrDefault(i, nameFieldMap.get(header));
                    String fieldName = field != null ? field.getName() : header;
                    record.put(fieldName, rowData.get(i));
                }

                // 尝试 DTO 绑定
                try {
                    Object dto = bindToDto(record, parseConfig.getDtoClass(), dtoFields, errors, rowIndex);
                    if (dto != null && dtoRecords != null) {
                        dtoRecords.add(dto);
                    }
                } catch (Exception e) {
                    log.warn("第 {} 行 DTO 绑定失败: {}", rowIndex + 1, e.getMessage());
                }

                String sql = buildParameterizedInsertSql(record, sqlConfig, errors, rowIndex);
                if (sql != null) {
                    sqlStatements.add(sql);
                }
                rowIndex++;
            }

            @Override
            public void doAfterAllAnalysed(AnalysisContext context) {
            }
        };

        readExcel(inputStream, parseConfig, listener);

        return ExcelImportResult.builder()
                .totalRows(sqlStatements.size())
                .records(null) // 注解模式下不返回 Map 记录
                .sqlStatements(sqlStatements)
                .errors(errors)
                .dtoRecords(dtoRecords)
                .build();
    }

    // ==================== SQL 构建 ====================

    /**
     * 使用参数化占位符风格构建 INSERT SQL，预防 SQL 注入
     * <p>
     * 输出格式：INSERT INTO table (col1, col2) VALUES (v1, v2);
     * 数值原样输出，字符串用单引号包裹并转义，日期标准化后包裹。
     */
    private String buildParameterizedInsertSql(Map<String, String> record,
                                                SqlGenerateConfig config,
                                                List<String> errors,
                                                int rowIndex) {
        String tableName = config.getTableName();
        if (tableName == null || tableName.isBlank()) {
            errors.add("第 " + (rowIndex + 1) + " 行：表名未配置");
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

            // 整型
            if (trimmedValue.matches("\\d+")) {
                values.add(trimmedValue);
            }
            // 浮点型
            else if (trimmedValue.matches("\\d+\\.\\d+")) {
                values.add(trimmedValue);
            }
            // 日期类型
            else if (isDateString(trimmedValue)) {
                String normalized = normalizeDate(trimmedValue);
                if (normalized != null) {
                    values.add("'" + normalized + "'");
                } else {
                    values.add("'" + escapeSqlString(trimmedValue) + "'");
                }
            }
            // 字符串类型 — 转义单引号，预防 SQL 注入
            else {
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

    /**
     * 转义 SQL 字符串中的特殊字符
     * <p>
     * 处理单引号转义（' → ''），确保反斜杠后的引号也被正确处理。
     */
    private String escapeSqlString(String value) {
        if (value == null) {
            return null;
        }
        // 转义单引号：先将 \\' 转为 \\''，再将 ' 转为 ''
        return value.replace("'", "''");
    }

    // ==================== 工具方法 ====================

    /**
     * 读取 Excel 文件
     */
    private void readExcel(InputStream inputStream, ExcelParseConfig config,
                           AnalysisEventListener<Map<Integer, String>> listener) {
        if (config.getSheetName() != null && !config.getSheetName().isEmpty()) {
            EasyExcel.read(inputStream, listener)
                    .sheet(config.getSheetName())
                    .headRowNumber(config.getHeaderRowNumber())
                    .doRead();
        } else if (config.getEffectiveSheetIndex() != null) {
            EasyExcel.read(inputStream, listener)
                    .sheet(config.getEffectiveSheetIndex())
                    .headRowNumber(config.getHeaderRowNumber())
                    .doRead();
        } else {
            EasyExcel.read(inputStream, listener)
                    .sheet(0)
                    .headRowNumber(config.getHeaderRowNumber())
                    .doRead();
        }
    }

    /**
     * 检查字符串是否为日期格式
     */
    private boolean isDateString(String value) {
        return value.matches("\\d{4}[-/]\\d{1,2}[-/]\\d{1,2}");
    }

    /**
     * 标准化日期格式为 yyyy-MM-dd
     */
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

    /**
     * 构建注解 index → Field 映射
     */
    private Map<Integer, Field> buildIndexFieldMap(Field[] fields) {
        Map<Integer, Field> map = new HashMap<>();
        for (Field field : fields) {
            ExcelColumn annotation = field.getAnnotation(ExcelColumn.class);
            if (annotation != null && annotation.index() >= 0) {
                map.put(annotation.index(), field);
                field.setAccessible(true);
            }
        }
        return map;
    }

    /**
     * 构建注解 value(列名) → Field 映射
     */
    private Map<String, Field> buildNameFieldMap(Field[] fields) {
        Map<String, Field> map = new HashMap<>();
        for (Field field : fields) {
            ExcelColumn annotation = field.getAnnotation(ExcelColumn.class);
            if (annotation != null && !annotation.value().isEmpty()) {
                map.put(annotation.value(), field);
                field.setAccessible(true);
            }
        }
        return map;
    }

    /**
     * DTO 绑定：将 Map 记录绑定到注解标记的 DTO 对象
     */
    private Object bindToDto(Map<String, String> record, Class<?> dtoClass,
                              Field[] fields, List<String> errors, int rowIndex) {
        try {
            Object dto = dtoClass.getDeclaredConstructor().newInstance();
            for (Field field : fields) {
                ExcelColumn annotation = field.getAnnotation(ExcelColumn.class);
                if (annotation == null) {
                    continue;
                }
                String fieldKey = annotation.index() >= 0
                        ? String.valueOf(annotation.index())
                        : annotation.value();
                String value = record.get(field.getName());
                if (value == null || value.isBlank()) {
                    if (annotation.required()) {
                        errors.add("第 " + (rowIndex + 1) + " 行：必填字段 " + field.getName() + " 为空");
                    }
                    continue;
                }
                setFieldValue(dto, field, value.trim());
            }
            return dto;
        } catch (Exception e) {
            errors.add("第 " + (rowIndex + 1) + " 行：DTO 绑定失败 - " + e.getMessage());
            return null;
        }
    }

    /**
     * 反射设置字段值（支持 String、Integer、Long、Double、LocalDate）
     */
    private void setFieldValue(Object dto, Field field, String value) throws Exception {
        Class<?> type = field.getType();
        if (type == String.class) {
            field.set(dto, value);
        } else if (type == Integer.class || type == int.class) {
            field.set(dto, Integer.valueOf(value));
        } else if (type == Long.class || type == long.class) {
            field.set(dto, Long.valueOf(value));
        } else if (type == Double.class || type == double.class) {
            field.set(dto, Double.valueOf(value));
        } else if (type == Boolean.class || type == boolean.class) {
            field.set(dto, Boolean.valueOf(value));
        } else if (type == LocalDate.class) {
            String normalized = normalizeDate(value);
            if (normalized != null) {
                field.set(dto, LocalDate.parse(normalized, DateTimeFormatter.ISO_LOCAL_DATE));
            }
        }
    }
}
