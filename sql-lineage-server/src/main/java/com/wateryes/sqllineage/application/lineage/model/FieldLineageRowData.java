package com.wateryes.sqllineage.application.lineage.model;

import com.alibaba.excel.annotation.ExcelProperty;
import com.alibaba.excel.annotation.write.style.ColumnWidth;
import com.alibaba.excel.annotation.write.style.HeadFontStyle;
import com.alibaba.excel.annotation.write.style.HeadStyle;
import com.alibaba.excel.enums.BooleanEnum;
import com.alibaba.excel.enums.poi.HorizontalAlignmentEnum;
import lombok.AllArgsConstructor;
import lombok.Data;
import lombok.NoArgsConstructor;

/**
 * 审计报告 - 字段级血缘 Sheet 数据模型
 *
 * @author wateryes
 */
@Data
@NoArgsConstructor
@AllArgsConstructor
@HeadStyle(horizontalAlignment = HorizontalAlignmentEnum.CENTER, fillForegroundColor = 44)
@HeadFontStyle(bold = BooleanEnum.TRUE, fontHeightInPoints = 12)
public class FieldLineageRowData {

    /** 源表 */
    @ExcelProperty("源表")
    @ColumnWidth(30)
    private String sourceTable;

    /** 源列 */
    @ExcelProperty("源列")
    @ColumnWidth(25)
    private String sourceColumn;

    /** 目标表 */
    @ExcelProperty("目标表")
    @ColumnWidth(30)
    private String targetTable;

    /** 目标列 */
    @ExcelProperty("目标列")
    @ColumnWidth(25)
    private String targetColumn;

    /** 关系类型 */
    @ExcelProperty("关系类型")
    @ColumnWidth(15)
    private String relationType;

    /** 置信度 */
    @ExcelProperty("置信度")
    @ColumnWidth(15)
    private String confidence;

    /** 解析来源 */
    @ExcelProperty("解析来源")
    @ColumnWidth(15)
    private String parseSource;
}
