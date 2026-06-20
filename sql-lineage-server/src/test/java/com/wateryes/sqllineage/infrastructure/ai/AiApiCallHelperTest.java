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
@DisplayName("AiApiCallHelper 单次调用与上游错误透传测试")
class AiApiCallHelperTest {

    private AiApiCallHelper helper;
    private AiUpstreamErrorContext upstreamErrorContext;

    @BeforeEach
    void setUp() {
        AiCallProperties properties = new AiCallProperties();
        properties.getRetry().setMaxAttempts(1);
        properties.getRetry().setAcquireTimeoutSeconds(5);
        upstreamErrorContext = new AiUpstreamErrorContext();
        helper = new AiApiCallHelper(new Semaphore(1, true), properties, upstreamErrorContext);
    }

    @Test
    @DisplayName("T-609-01: 调用成功应直接返回")
    void executeWithRetry_success() {
        String result = helper.executeWithRetry(() -> "ok", "test", 10);
        assertEquals("ok", result);
    }

    @Test
    @DisplayName("T-609-02: HTTP 429 失败不重试，仅调用一次")
    void executeWithRetry_noRetryOn429() {
        AtomicInteger calls = new AtomicInteger();
        BusinessException ex = assertThrows(BusinessException.class, () ->
                helper.executeWithRetry(() -> {
                    calls.incrementAndGet();
                    upstreamErrorContext.set(429, "{\"error\":\"rate limit\"}");
                    throw HttpClientErrorException.create(
                            HttpStatus.TOO_MANY_REQUESTS, "Too Many Requests", null,
                            "{}".getBytes(StandardCharsets.UTF_8),
                            StandardCharsets.UTF_8);
                }, "test", 10));

        assertEquals(BizCode.AI_CALL_FAILED, ex.getBizCode());
        assertEquals(1, calls.get());
        assertTrue(ex.getMessage().contains("HTTP 429"));
        assertTrue(ex.getMessage().contains("rate limit"));
    }

    @Test
    @DisplayName("T-609-03: Context 有 503 时错误消息含上游 body")
    void buildFailureMessage_withContext503() {
        upstreamErrorContext.set(503, "{\"error\":{\"message\":\"server busy\"}}");
        String message = helper.buildFailureMessage(new RuntimeException("ignored"));
        assertTrue(message.contains("HTTP 503"));
        assertTrue(message.contains("server busy"));
    }

    @Test
    @DisplayName("T-609-04: 可提取 HTTP 响应体")
    void extractResponseBody_fromRestClientException() {
        RestClientResponseException ex = HttpClientErrorException.create(
                HttpStatus.TOO_MANY_REQUESTS, "Too Many Requests", null,
                "{\"error\":\"rate limit\"}".getBytes(StandardCharsets.UTF_8),
                StandardCharsets.UTF_8);
        assertTrue(helper.extractResponseBody(ex).contains("rate limit"));
        assertEquals(429, helper.extractHttpStatus(ex));
    }

    @Test
    @DisplayName("T-609-05: getLastUpstreamError 可读取拦截器写入的错误")
    void getLastUpstreamError_afterFailure() {
        upstreamErrorContext.set(429, "{\"error\":\"quota\"}");
        assertNotNull(helper.getLastUpstreamError());
        assertEquals(429, helper.getLastUpstreamError().httpStatus());
    }
}
