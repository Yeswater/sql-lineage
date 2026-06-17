package com.wateryes.sqllineage.interfaces.rest.dto;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

/**
 * 重试请求
 *
 * @author wateryes
 */
@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class RetryRequest {

    /** 错误日志 ID（与 taskId 二选一） */
    private Long errorLogId;

    /** 任务 ID（与 errorLogId 二选一） */
    private String taskId;
}
