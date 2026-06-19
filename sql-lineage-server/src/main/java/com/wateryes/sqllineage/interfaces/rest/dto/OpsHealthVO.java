package com.wateryes.sqllineage.interfaces.rest.dto;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.util.List;

/**
 * 运维中心健康看板 VO
 */
@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class OpsHealthVO {

    private List<ServiceHealthVO> services;
    private List<MiddlewareHealthVO> middleware;
    private ResourceUsageVO resources;
    private List<ThreadPoolSummaryVO> threadPools;
}
