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
 * AI API 统一调用辅助类——全局并发控制 + 限流指数退避重试
 * <p>
 * 单 API Key 场景下，避免多路径（导入 Graph、智能助手、自动修复等）并发打满上游配额。
 * 参考 DeepSeek 官方文档：429 并发/速率超限、503 繁忙时应退避重试。
 *
 * @see <a href="https://api-docs.deepseek.com/zh-cn/quick_start/rate_limit">限速与隔离</a>
 * @see <a href="https://api-docs.deepseek.com/zh-cn/quick_start/error_codes">错误码</a>
 */
@Component
public class AiApiCallHelper {

    private static final Logger log = LoggerFactory.getLogger(AiApiCallHelper.class);

    private final Semaphore aiConcurrencySemaphore;
    private final AiCallProperties aiCallProperties;

    public AiApiCallHelper(@Qualifier("aiConcurrencySemaphore") Semaphore aiConcurrencySemaphore,
                           AiCallProperties aiCallProperties) {
        this.aiConcurrencySemaphore = aiConcurrencySemaphore;
        this.aiCallProperties = aiCallProperties;
    }

    /**
     * 在全局 AI 并发控制下执行调用，并对可重试错误做指数退避
     *
     * @param callSupplier 实际 AI 调用
     * @param callSite     调用来源标识（用于日志）
     * @param promptLen    提示词长度（用于诊断）
     * @return AI 响应文本
     */
    public String executeWithRetry(Supplier<String> callSupplier, String callSite, int promptLen) {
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
            return invokeWithRetry(callSupplier, callSite, promptLen);
        } finally {
            aiConcurrencySemaphore.release();
        }
    }

    private String invokeWithRetry(Supplier<String> callSupplier, String callSite, int promptLen) {
        int maxAttempts = aiCallProperties.getRetry().getMaxAttempts();
        Exception lastException = null;
        for (int attempt = 1; attempt <= maxAttempts; attempt++) {
            log.debug("AI 调用开始: site={}, attempt={}/{}, promptLen={}, permits={}, queue={}",
                    callSite, attempt, maxAttempts, promptLen,
                    aiConcurrencySemaphore.availablePermits(), aiConcurrencySemaphore.getQueueLength());
            try {
                String response = callSupplier.get();
                if (attempt > 1) {
                    log.info("AI 调用重试成功: site={}, attempt={}, responseLen={}",
                            callSite, attempt, response != null ? response.length() : 0);
                }
                return response;
            } catch (BusinessException e) {
                lastException = e;
                if (!handleRetryableFailure(e, callSite, attempt, maxAttempts)) {
                    throw e;
                }
            } catch (RestClientException e) {
                lastException = e;
                if (!handleRetryableFailure(e, callSite, attempt, maxAttempts)) {
                    throw toBusinessException(e);
                }
            } catch (Exception e) {
                lastException = e;
                if (!handleRetryableFailure(e, callSite, attempt, maxAttempts)) {
                    throw new BusinessException(BizCode.AI_CALL_FAILED, "AI 调用失败: " + e.getMessage());
                }
            }
        }
        throw toBusinessException(lastException);
    }

    private boolean handleRetryableFailure(Exception e, String callSite, int attempt, int maxAttempts) {
        int httpStatus = extractHttpStatus(e);
        boolean retryable = isRetryable(e, httpStatus);
        log.warn("AI 调用失败: site={}, attempt={}/{}, httpStatus={}, retryable={}, err={}",
                callSite, attempt, maxAttempts, httpStatus, retryable, truncate(e.getMessage(), 200));

        if (!retryable || attempt >= maxAttempts) {
            return false;
        }

        long baseBackoff = aiCallProperties.getRetry().getBaseBackoffMs();
        long maxBackoff = aiCallProperties.getRetry().getMaxBackoffMs();
        long backoffMs = Math.min(baseBackoff * (1L << (attempt - 1)), maxBackoff);
        log.warn("AI 可重试错误，{}ms 后进行第 {} 次重试: site={}", backoffMs, attempt + 1, callSite);
        sleepQuietly(backoffMs);
        return true;
    }

    /**
     * 判断是否为可重试错误（限流、过载、反序列化失败等瞬态错误）
     *
     * @param e          异常
     * @param httpStatus HTTP 状态码，未知时为 0
     * @return 是否应退避重试
     */
    boolean isRetryable(Exception e, int httpStatus) {
        if (httpStatus == 429 || httpStatus == 500 || httpStatus == 502 || httpStatus == 503) {
            return true;
        }
        String msg = collectMessage(e).toLowerCase();
        return msg.contains("rate limit")
                || msg.contains("too many requests")
                || msg.contains("extracting response for type")
                || msg.contains("chatcompletion")
                || msg.contains("overloaded")
                || msg.contains("temporarily unavailable")
                || msg.contains("server is busy");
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

    private BusinessException toBusinessException(Exception e) {
        if (e instanceof BusinessException be) {
            return be;
        }
        if (e instanceof RestClientException) {
            return new BusinessException(BizCode.AI_CALL_FAILED, "AI 服务响应异常: " + e.getMessage());
        }
        return new BusinessException(BizCode.AI_CALL_FAILED,
                "AI 调用失败: " + (e != null ? e.getMessage() : "未知错误"));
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

    private void sleepQuietly(long millis) {
        try {
            Thread.sleep(millis);
        } catch (InterruptedException ie) {
            Thread.currentThread().interrupt();
            throw new BusinessException(BizCode.AI_CALL_FAILED, "AI 重试等待被中断");
        }
    }

    private String truncate(String text, int maxLen) {
        if (text == null) {
            return "";
        }
        return text.length() <= maxLen ? text : text.substring(0, maxLen) + "...";
    }
}
