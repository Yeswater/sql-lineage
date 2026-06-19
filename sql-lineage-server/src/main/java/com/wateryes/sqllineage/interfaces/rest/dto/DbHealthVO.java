package com.wateryes.sqllineage.interfaces.rest.dto;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

/**
 * 数据库连接池健康状态 VO
 */
@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class DbHealthVO {

    /** 是否在线 */
    private boolean online;

    /** 活跃连接数 */
    private int poolActive;

    /** 连接池容量 */
    private int poolMax;
}
