package com.wateryes.sqllineage.domain.excel.model;

import lombok.Builder;
import lombok.Data;

import java.util.Map;

/**
 * Excel 解析配置
 *
 * @author wateryes
 */
@Data
@Builder
public class ExcelParseConfig {

    /** 要解析的 Sheet 名称 */
    private String sheetName;

    /** 要解析的 Sheet 索引（从 0 开始） */
    private Integer sheetIndex;

    /** 列名映射：Excel 列名 → Java 字段名 */
    private Map<String, String> columnMapping;

    /** 是否有表头行 */
    private boolean hasHeader;

    /** 表头所在行号（从 1 开始） */
    @Builder.Default
    private Integer headerRowNumber = 1;

    /** 批量处理大小（默认 1000） */
    @Builder.Default
    private Integer batchSize = 1000;

    /** 是否启用流式处理（边解析边生成 SQL，避免全量驻留内存） */
    @Builder.Default
    private boolean streaming = true;

    /** DTO 类型（启用注解驱动解析时设置，取代 columnMapping） */
    private Class<?> dtoClass;

    public String getEffectiveSheetName() {
        return sheetName;
    }

    public Integer getEffectiveSheetIndex() {
        return sheetIndex;
    }
}
