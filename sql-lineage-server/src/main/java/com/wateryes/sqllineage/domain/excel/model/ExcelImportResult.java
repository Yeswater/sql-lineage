package com.wateryes.sqllineage.domain.excel.model;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.util.List;
import java.util.Map;

/**
 * Excel 导入结果
 *
 * @author wateryes
 */
@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class ExcelImportResult {

    /** 总行数 */
    private long totalRows;

    /** 解析出的记录（流式模式下可能为空） */
    private List<Map<String, String>> records;

    /** 生成的 INSERT SQL 语句 */
    private List<String> sqlStatements;

    /** 解析过程中的错误 */
    private List<String> errors;

    /** 注解模式下的 DTO 解析结果 */
    private List<?> dtoRecords;
}
