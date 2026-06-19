package com.wateryes.sqllineage.interfaces.rest.dto;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

/**
 * 数据源元数据同步结果
 */
@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class DatasourceSyncResultVO {

    /** 数据源 ID */
    private Long datasourceId;

    /** 数据源名称 */
    private String datasourceName;

    /** 新增或更新的表数量 */
    private int syncedTables;

    /** 无变化的表数量 */
    private int unchangedTables;

    /** 同步失败的表数量 */
    private int failedTables;

    /** 耗时（毫秒） */
    private long durationMs;
}
