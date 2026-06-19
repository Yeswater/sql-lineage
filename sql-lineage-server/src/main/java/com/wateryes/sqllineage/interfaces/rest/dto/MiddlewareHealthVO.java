package com.wateryes.sqllineage.interfaces.rest.dto;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

/**
 * 中间件健康项 VO
 */
@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class MiddlewareHealthVO {

    /** 中间件名称 */
    private String name;

    /** 状态：UP / DOWN */
    private String status;

    /** 消息积压 */
    private Integer lag;

    /** 连接数描述 */
    private String connections;
}
