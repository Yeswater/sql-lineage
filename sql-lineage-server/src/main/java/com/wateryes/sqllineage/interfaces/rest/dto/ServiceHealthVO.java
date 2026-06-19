package com.wateryes.sqllineage.interfaces.rest.dto;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

/**
 * 服务健康项 VO
 */
@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class ServiceHealthVO {

    /** 服务名称 */
    private String name;

    /** 状态：UP / DOWN */
    private String status;

    /** 延迟毫秒 */
    private Integer latencyMs;
}
