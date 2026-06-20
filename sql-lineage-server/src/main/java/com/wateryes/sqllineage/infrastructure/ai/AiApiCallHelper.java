package com.wateryes.sqllineage.infrastructure.ai;

import com.wateryes.sqllineage.domain.shared.BizCode;
import com.wateryes.sqllineage.domain.shared.BusinessException;
import com.wateryes.sqllineage.infrastructure.config.AiCallProperties;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Qualifier;
import org.springframework.stereotype.Component;
import org.springframework.web.client.RestClientException;
import org.springframework.web.client.RestClientResponseException;

import java.util.concurrent.Semaphore;
import java.util.concurrent.TimeUnit;
import java.util.function.Supplier;

/**
 * AI API 统一调用辅助类——全局并发控制，单次调用（不自动重试）
 * <p>
 * 单 API Key 场景下避免多路径并发打满上游配额；失败时透传 {@link AiUpstreamErrorContext} 中的原始 HTTP 错误，
 * 由页面手动重试。
 */
@Component
public class AiApiCallHelper {

    private static final Logger log = LoggerFactory.getLogger(AiApiCallHelper.class);

    private static final int MESSAGE_BODY_MAX_LEN = 500;

    private final Semaphore aiConcurrencySemaphore;
    private final AiCallProperties aiCallProperties;
    private final AiUpstreamErrorContext upstreamErrorContext;

    public AiApiCallHelper(@Qualifier("aiConcurrencySemaphore") Semaphore aiConcurrencySemaphore,
                           AiCallProperties aiCallProperties,
                           AiUpstreamErrorContext upstreamErrorContext) {
        this.aiConcurrencySemaphore = aiConcurrencySemaphore;
        this.aiCallProperties = aiCallProperties;
        this.upstreamErrorContext = upstreamErrorContext;
    }

    /**
     * 在全局 AI 并发控制下执行单次调用（失败不重试，方法名保留兼容）
     *
     * @param callSupplier 实际 AI 调用
     * @param callSite     调用来源标识（用于日志）
     * @param promptLen    提示词长度（用于诊断）
     * @return AI 响应文本
     */
    public String executeWithRetry(Supplier<String> callSupplier, String callSite, int promptLen) {
        upstreamErrorContext.clear();
        int acquireTimeout = aiCallProperties.getRetry().getAcquireTimeoutSeconds();
        try {
            if (!aiConcurrencySemaphore.tryAcquire(acquireTimeout, TimeUnit.SECONDS)) {
                throw new BusinessException(BizCode.AI_CALL_FAILED,
                        "AI 服务繁忙，等待并发许可超时（" + acquireTimeout + "s）");
            }
        } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
            throw new BusinessException(BizCode.AI_CALL_FAILED, "AI 调用被中断: " + e.getMessage());
        }

        try {
            return invokeOnce(callSupplier, callSite, promptLen);
        } finally {
            aiConcurrencySemaphore.release();
        }
    }

    /**
     * 读取当前线程最近一次 AI 调用的上游错误（调用失败后、下一次调用前有效）
     */
    public AiUpstreamError getLastUpstreamError() {
        return upstreamErrorContext.getOptional().orElse(null);
    }

    private String invokeOnce(Supplier<String> callSupplier, String callSite, int promptLen) {
        log.debug("AI 调用开始: site={}, promptLen={}, permits={}, queue={}",
                callSite, promptLen,
                aiConcurrencySemaphore.availablePermits(), aiConcurrencySemaphore.getQueueLength());
        try {
            return callSupplier.get();
        } catch (BusinessException e) {
            logAiFailureDetails(e, callSite);
            throw e;
        } catch (RestClientException e) {
            logAiFailureDetails(e, callSite);
            throw toBusinessException(e);
        } catch (Exception e) {
            logAiFailureDetails(e, callSite);
            throw new BusinessException(BizCode.AI_CALL_FAILED, "AI 调用失败: " + e.getMessage());
        }
    }

    private void logAiFailureDetails(Exception e, String callSite) {
        int httpStatus = resolveHttpStatus(e);
        String responseBody = resolveResponseBody(e);
        log.error("AI 调用失败: site={}, httpStatus={}, responseBody={}, exceptionChain={}",
                callSite, httpStatus, truncate(responseBody, 800), truncate(collectMessage(e), 800), e);
    }

    private BusinessException toBusinessException(Exception e) {
        if (e instanceof BusinessException be) {
            return be;
        }
        return new BusinessException(BizCode.AI_CALL_FAILED, buildFailureMessage(e));
    }

    String buildFailureMessage(Throwable e) {
        int httpStatus = resolveHttpStatus(e);
        String body = resolveResponseBody(e);
        if (httpStatus > 0 || (body != null && !body.isBlank())) {
            return formatUpstreamMessage(httpStatus, body);
        }
        if (e instanceof RestClientException) {
            return "AI 服务响应异常: " + e.getMessage();
        }
        return "AI 调用失败: " + (e != null ? e.getMessage() : "未知错误");
    }

    String formatUpstreamMessage(int httpStatus, String body) {
        String label = switch (httpStatus) {
            case 429 -> "AI 上游限流";
            case 503 -> "AI 上游服务繁忙";
            case 500, 502 -> "AI 上游内部错误";
            default -> httpStatus > 0 ? "AI 上游异常" : "AI 服务响应异常";
        };
        if (httpStatus > 0 && body != null && !body.isBlank()) {
            return label + " (HTTP " + httpStatus + "): " + truncate(body, MESSAGE_BODY_MAX_LEN);
        }
        if (httpStatus > 0) {
            return label + " (HTTP " + httpStatus + ")";
        }
        return label;
    }

    private int resolveHttpStatus(Throwable e) {
        return upstreamErrorContext.getOptional()
                .map(AiUpstreamError::httpStatus)
                .filter(status -> status > 0)
                .orElseGet(() -> extractHttpStatus(e));
    }

    private String resolveResponseBody(Throwable e) {
        return upstreamErrorContext.getOptional()
                .map(AiUpstreamError::responseBody)
                .filter(body -> body != null && !body.isBlank())
                .orElseGet(() -> extractResponseBody(e));
    }

    /**
     * 从异常链提取 HTTP 响应体
     */
    String extractResponseBody(Throwable e) {
        Throwable current = e;
        while (current != null) {
            if (current instanceof RestClientResponseException rre) {
                String body = rre.getResponseBodyAsString();
                if (body != null && !body.isBlank()) {
                    return body;
                }
            }
            current = current.getCause();
        }
        return "";
    }

    /**
     * 从异常链提取 HTTP 状态码
     */
    int extractHttpStatus(Throwable e) {
        Throwable current = e;
        while (current != null) {
            if (current instanceof RestClientResponseException rre) {
                return rre.getStatusCode().value();
            }
            current = current.getCause();
        }
        return 0;
    }

    private String collectMessage(Throwable e) {
        StringBuilder sb = new StringBuilder();
        Throwable current = e;
        while (current != null) {
            if (current.getMessage() != null) {
                sb.append(current.getMessage()).append(' ');
            }
            current = current.getCause();
        }
        return sb.toString();
    }

    private String truncate(String text, int maxLen) {
        if (text == null) {
            return "";
        }
        return text.length() <= maxLen ? text : text.substring(0, maxLen) + "...";
    }
}
