package com.wateryes.sqllineage.interfaces.rest.dto;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

/**
 * 系统资源使用率 VO
 */
@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class ResourceUsageVO {

    /** CPU 使用率（百分比） */
    private int cpuUsage;

    /** 内存使用率（百分比） */
    private int memoryUsage;

    /** 磁盘使用率（百分比） */
    private int diskUsage;
}
