package com.wateryes.easyexcel.service.impl;

import com.alibaba.excel.EasyExcel;
import com.alibaba.excel.context.AnalysisContext;
import com.alibaba.excel.event.AnalysisEventListener;
import com.alibaba.excel.exception.ExcelAnalysisStopException;
import com.wateryes.easyexcel.model.ExcelImportResult;
import com.wateryes.easyexcel.model.ExcelParseConfig;
import com.wateryes.easyexcel.model.SqlGenerateConfig;
import com.wateryes.easyexcel.service.ExcelParserService;
import org.springframework.stereotype.Service;

import java.io.InputStream;
import java.text.SimpleDateFormat;
import java.util.*;
import java.util.stream.Collectors;

@Service
public class ExcelParserServiceImpl implements ExcelParserService {

    @Override
    public List<Map<String, String>> parseExcel(InputStream inputStream, ExcelParseConfig config) {
        List<Map<String, String>> resultList = Collections.synchronizedList(new ArrayList<>());
        Map<String, String> columnMapping = config.getColumnMapping();

        AnalysisEventListener<Map<Integer, String>> listener = new AnalysisEventListener<>() {
            private List<String> headers;

            @Override
            public void invokeHeadMap(Map<Integer, String> headMap, AnalysisContext context) {
                this.headers = new ArrayList<>();
                for (int i = 0; i < headMap.size(); i++) {
                    String head = headMap.get(i);
                    if (head != null) {
                        if (columnMapping.containsKey(head)) {
                            headers.add(columnMapping.get(head));
                        } else {
                            headers.add(head);
                        }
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

        return resultList;
    }

    @Override
    public ExcelImportResult parseAndGenerateSql(InputStream inputStream,
                                                  ExcelParseConfig parseConfig,
                                                  SqlGenerateConfig sqlConfig) {
        List<Map<String, String>> records = parseExcel(inputStream, parseConfig);
        List<String> errors = new ArrayList<>();
        List<String> sqlStatements = new ArrayList<>();

        for (int i = 0; i < records.size(); i++) {
            Map<String, String> record = records.get(i);
            String sql = buildInsertSql(record, sqlConfig, errors, i);
            if (sql != null) {
                sqlStatements.add(sql);
            }
        }

        return ExcelImportResult.builder()
                .totalRows(records.size())
                .records(records)
                .sqlStatements(sqlStatements)
                .errors(errors)
                .build();
    }

    private String buildInsertSql(Map<String, String> record,
                                  SqlGenerateConfig config,
                                  List<String> errors,
                                  int rowIndex) {
        String tableName = config.getTableName();
        if (tableName == null || tableName.isBlank()) {
            errors.add("表名未配置");
            return null;
        }

        List<String> columns = new ArrayList<>();
        List<String> values = new ArrayList<>();
        SimpleDateFormat dateFormat = new SimpleDateFormat(config.getDateFormat());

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
            } else if (trimmedValue.matches("\\d{4}[-/]\\d{1,2}[-/]\\d{1,2}")) {
                values.add("'" + trimmedValue + "'");
            } else {
                String escaped = trimmedValue.replace("'", "''");
                values.add("'" + escaped + "'");
            }
        }

        if (columns.isEmpty()) {
            return null;
        }

        String cols = String.join(", ", columns);
        String vals = String.join(", ", values);
        return "INSERT INTO " + tableName + " (" + cols + ") VALUES (" + vals + ");";
    }
}
