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
 * 审计报告 - 表级血缘 Sheet 数据模型
 *
 * @author wateryes
 */
@Data
@NoArgsConstructor
@AllArgsConstructor
@HeadStyle(horizontalAlignment = HorizontalAlignmentEnum.CENTER, fillForegroundColor = 44)
@HeadFontStyle(bold = BooleanEnum.TRUE, fontHeightInPoints = 12)
public class TableLineageRowData {

    /** 表名 */
    @ExcelProperty("表名")
    @ColumnWidth(40)
    private String tableName;

    /** 节点类型：source / target */
    @ExcelProperty("节点类型")
    @ColumnWidth(15)
    private String nodeType;

    /** 涉及列 */
    @ExcelProperty("涉及列")
    @ColumnWidth(50)
    private String columns;
}
