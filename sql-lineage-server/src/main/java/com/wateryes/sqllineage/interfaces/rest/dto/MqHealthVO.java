package com.wateryes.sqllineage.interfaces.rest.dto;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

/**
 * 消息队列（RocketMQ）健康状态 VO
 */
@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class MqHealthVO {

    /** 是否在线 */
    private boolean online;

    /** 最近连接时间 */
    private String lastConnected;
}
