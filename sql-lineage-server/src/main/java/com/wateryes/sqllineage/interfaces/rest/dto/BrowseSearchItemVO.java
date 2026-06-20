package com.wateryes.sqllineage.interfaces.rest.dto;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

/**
 * 血缘浏览搜索项
 */
@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class BrowseSearchItemVO {

    /** 展示名称 */
    private String name;

    /** 完整表名（schema.table） */
    private String tableName;

    /** 可选列名 */
    private String columnName;

    /** 来源描述 */
    private String source;
}
