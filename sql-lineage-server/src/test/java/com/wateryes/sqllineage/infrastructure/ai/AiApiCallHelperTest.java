package com.wateryes.sqllineage.infrastructure.ai;

import com.wateryes.sqllineage.domain.shared.BizCode;
import com.wateryes.sqllineage.domain.shared.BusinessException;
import com.wateryes.sqllineage.infrastructure.config.AiCallProperties;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.http.HttpStatus;
import org.springframework.web.client.HttpClientErrorException;
import org.springframework.web.client.RestClientResponseException;

import java.nio.charset.StandardCharsets;
import java.util.concurrent.Semaphore;
import java.util.concurrent.atomic.AtomicInteger;

import static org.junit.jupiter.api.Assertions.*;

/**
 * AiApiCallHelper 单元测试
 */
@DisplayName("AiApiCallHelper 限流重试测试")
class AiApiCallHelperTest {

    private AiApiCallHelper helper;

    @BeforeEach
    void setUp() {
        AiCallProperties properties = new AiCallProperties();
        properties.getRetry().setMaxAttempts(3);
        properties.getRetry().setBaseBackoffMs(10L);
        properties.getRetry().setMaxBackoffMs(50L);
        properties.getRetry().setAcquireTimeoutSeconds(5);
        helper = new AiApiCallHelper(new Semaphore(1, true), properties);
    }

    @Test
    @DisplayName("T-609-01: HTTP 429 应判定为可重试")
    void isRetryable_http429() {
        RestClientResponseException ex = HttpClientErrorException.create(
                HttpStatus.TOO_MANY_REQUESTS, "Too Many Requests", null,
                "{\"error\":\"rate limit\"}".getBytes(StandardCharsets.UTF_8),
                StandardCharsets.UTF_8);
        assertTrue(helper.isRetryable(ex, 429));
    }

    @Test
    @DisplayName("T-609-02: ChatCompletion 反序列化错误消息应可重试")
    void isRetryable_chatCompletionMessage() {
        Exception ex = new RuntimeException(
                "Error while extracting response for type [OpenAiApi$ChatCompletion]");
        assertTrue(helper.isRetryable(ex, 0));
    }

    @Test
    @DisplayName("T-609-03: HTTP 400 且非限流关键词不可重试")
    void isRetryable_http400_notRetryable() {
        Exception ex = new RuntimeException("bad request");
        assertFalse(helper.isRetryable(ex, 400));
    }

    @Test
    @DisplayName("T-609-04: 第二次调用成功应返回结果")
    void executeWithRetry_secondAttemptSuccess() {
        AtomicInteger calls = new AtomicInteger();
        String result = helper.executeWithRetry(() -> {
            if (calls.incrementAndGet() == 1) {
                throw HttpClientErrorException.create(
                        HttpStatus.TOO_MANY_REQUESTS, "Too Many Requests", null,
                        "{}".getBytes(StandardCharsets.UTF_8),
                        StandardCharsets.UTF_8);
            }
            return "ok";
        }, "test", 10);

        assertEquals("ok", result);
        assertEquals(2, calls.get());
    }

    @Test
    @DisplayName("T-609-05: 重试耗尽后抛出 BusinessException")
    void executeWithRetry_exhausted() {
        AtomicInteger calls = new AtomicInteger();
        BusinessException ex = assertThrows(BusinessException.class, () ->
                helper.executeWithRetry(() -> {
                    calls.incrementAndGet();
                    throw HttpClientErrorException.create(
                            HttpStatus.TOO_MANY_REQUESTS, "Too Many Requests", null,
                            "{}".getBytes(StandardCharsets.UTF_8),
                            StandardCharsets.UTF_8);
                }, "test", 10));

        assertEquals(BizCode.AI_CALL_FAILED, ex.getBizCode());
        assertEquals(3, calls.get());
    }
}
