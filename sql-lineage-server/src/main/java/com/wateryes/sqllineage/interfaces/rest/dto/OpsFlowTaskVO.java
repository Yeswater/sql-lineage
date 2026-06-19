package com.wateryes.sqllineage.interfaces.rest.dto;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

/**
 * 运维中心流程任务 VO
 */
@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class OpsFlowTaskVO {

    private String taskId;
    private String sqlPreview;
    private int tables;
    private String status;
    private String createdAt;
}
