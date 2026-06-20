package com.wateryes.sqllineage.infrastructure.config;

import lombok.Data;
import org.springframework.boot.context.properties.ConfigurationProperties;
import org.springframework.stereotype.Component;

/**
 * AI 调用并发与超时相关配置
 */
@Data
@Component
@ConfigurationProperties(prefix = "sqllineage.ai")
public class AiCallProperties {

    /** 调用子配置（并发许可；maxAttempts 固定为 1，不自动重试） */
    private Retry retry = new Retry();

    /**
     * AI 调用参数
     */
    @Data
    public static class Retry {

        /** 最大尝试次数（固定为 1，禁止服务端自动重试） */
        private int maxAttempts = 1;

        /** 退避基数（毫秒） */
        private long baseBackoffMs = 2_000L;

        /** 退避上限（毫秒） */
        private long maxBackoffMs = 30_000L;

        /** 获取并发许可超时（秒） */
        private int acquireTimeoutSeconds = 120;
    }
}
