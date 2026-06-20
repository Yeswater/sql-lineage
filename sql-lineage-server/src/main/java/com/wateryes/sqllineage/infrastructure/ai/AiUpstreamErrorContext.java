package com.wateryes.sqllineage.infrastructure.ai;

import org.springframework.stereotype.Component;

import java.util.Optional;

/**
 * 线程内 DeepSeek 上游错误上下文——由响应拦截器写入，供 {@link AiApiCallHelper} 与调用方读取
 */
@Component
public class AiUpstreamErrorContext {

    private static final ThreadLocal<AiUpstreamError> HOLDER = new ThreadLocal<>();

    /**
     * 记录上游错误
     */
    public void set(int httpStatus, String responseBody) {
        HOLDER.set(new AiUpstreamError(httpStatus, responseBody));
    }

    /**
     * 读取当前线程的上游错误
     */
    public Optional<AiUpstreamError> getOptional() {
        return Optional.ofNullable(HOLDER.get());
    }

    /**
     * 清除当前线程上下文
     */
    public void clear() {
        HOLDER.remove();
    }
}
