package com.wateryes.sqllineage.interfaces.rest.dto;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

/**
 * 错误日志查询参数
 *
 * @author wateryes
 */
@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class ErrorLogQuery {

    /** 页码，从 0 开始 */
    @Builder.Default
    private int page = 0;

    /** 每页大小 */
    @Builder.Default
    private int size = 20;

    /** 重试状态筛选（可选） */
    private String retryStatus;
}
