package com.wateryes.sqllineage.infrastructure.config;

import lombok.Data;
import org.springframework.boot.context.properties.ConfigurationProperties;
import org.springframework.stereotype.Component;

/**
 * AI 调用重试与并发相关配置
 */
@Data
@Component
@ConfigurationProperties(prefix = "sqllineage.ai")
public class AiCallProperties {

    /** 重试子配置 */
    private Retry retry = new Retry();

    /**
     * 指数退避重试参数
     */
    @Data
    public static class Retry {

        /** 最大尝试次数（含首次） */
        private int maxAttempts = 5;

        /** 退避基数（毫秒） */
        private long baseBackoffMs = 2_000L;

        /** 退避上限（毫秒） */
        private long maxBackoffMs = 30_000L;

        /** 获取并发许可超时（秒） */
        private int acquireTimeoutSeconds = 120;
    }
}
