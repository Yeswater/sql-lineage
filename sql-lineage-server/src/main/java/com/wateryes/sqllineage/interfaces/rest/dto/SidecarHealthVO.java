package com.wateryes.sqllineage.interfaces.rest.dto;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

/**
 * Sidecar 健康状态 VO
 */
@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class SidecarHealthVO {

    /** 是否在线 */
    private boolean online;

    /** 响应延迟（毫秒） */
    private int latency;
}
