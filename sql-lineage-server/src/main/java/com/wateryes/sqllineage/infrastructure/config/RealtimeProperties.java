package com.wateryes.sqllineage.infrastructure.config;

import lombok.Data;
import org.springframework.boot.context.properties.ConfigurationProperties;
import org.springframework.stereotype.Component;

/**
 * 实时血缘相关配置
 */
@Data
@Component
@ConfigurationProperties(prefix = "sqllineage.realtime")
public class RealtimeProperties {

    /** 是否启用 CDC 模拟器 */
    private boolean simulatorEnabled = true;

    /** CDC 模拟器定时间隔（毫秒），默认 10 分钟 */
    private long simulatorIntervalMs = 600_000L;

    /** SQL 流 API 仅暴露最近 N 条记录（分页总量上限） */
    private int sqlStreamMaxRecords = 200;

    /** SQL 流 API 默认每页条数 */
    private int sqlStreamDefaultPageSize = 10;

    /** 流图聚合最近事件条数上限 */
    private int flowGraphLimit = 50;
}
