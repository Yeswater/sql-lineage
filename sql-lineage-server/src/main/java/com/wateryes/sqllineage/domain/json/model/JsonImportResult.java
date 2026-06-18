package com.wateryes.sqllineage.domain.json.model;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.util.List;
import java.util.Map;

/**
 * JSON 导入结果
 * <p>
 * 与 {@link com.wateryes.sqllineage.domain.excel.model.ExcelImportResult} 对应，
 * 包含 JSON 解析后的元信息和生成的 SQL 语句。
 *
 * @author wateryes
 */
@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class JsonImportResult {

    /** 解析出的总记录数 */
    private long totalRows;

    /** 解析出的原始记录（预览用，流式模式下可能为空） */
    private List<Map<String, String>> records;

    /** 生成的 INSERT SQL 语句 */
    private List<String> sqlStatements;

    /** 解析过程中的错误 */
    private List<String> errors;

    /** 选用的 JSON Path */
    private String selectedPath;
}
