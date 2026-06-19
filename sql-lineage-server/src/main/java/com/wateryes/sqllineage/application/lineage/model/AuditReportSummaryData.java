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
 * 审计报告 - 血缘摘要 Sheet 数据模型
 *
 * @author wateryes
 */
@Data
@NoArgsConstructor
@AllArgsConstructor
@HeadStyle(horizontalAlignment = HorizontalAlignmentEnum.CENTER, fillForegroundColor = 44)
@HeadFontStyle(bold = BooleanEnum.TRUE, fontHeightInPoints = 12)
public class AuditReportSummaryData {

    /** 指标名称 */
    @ExcelProperty("指标名称")
    @ColumnWidth(20)
    private String metricName;

    /** 指标值 */
    @ExcelProperty("指标值")
    @ColumnWidth(60)
    private String metricValue;
}
