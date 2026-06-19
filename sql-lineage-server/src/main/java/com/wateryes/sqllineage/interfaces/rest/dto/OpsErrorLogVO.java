package com.wateryes.sqllineage.interfaces.rest.dto;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

/**
 * 运维中心错误日志 VO
 */
@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class OpsErrorLogVO {

    private Long id;
    private String taskId;
    private String errorType;
    private String errorMessage;
    private String status;
    private String createdAt;
}
