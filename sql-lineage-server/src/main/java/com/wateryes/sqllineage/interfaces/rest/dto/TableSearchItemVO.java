package com.wateryes.sqllineage.interfaces.rest.dto;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

/**
 * 全局搜索——表结果项
 */
@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class TableSearchItemVO {

    /** 表标识（元数据 ID 或表名） */
    private String id;

    /** 完整表名，如 dws.trade_daily */
    private String name;

    /** 数据源名称或来源说明 */
    private String source;

    /** 行数（元数据不可用时为 0） */
    private int rowCount;

    /** 列数 */
    private int columnCount;

    /** 表描述 */
    private String description;
}
