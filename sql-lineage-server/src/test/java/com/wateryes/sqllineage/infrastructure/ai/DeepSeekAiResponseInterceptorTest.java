package com.wateryes.sqllineage.infrastructure.ai;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.http.HttpStatus;
import org.springframework.http.client.ClientHttpRequestExecution;
import org.springframework.mock.http.client.MockClientHttpRequest;
import org.springframework.mock.http.client.MockClientHttpResponse;

import java.io.IOException;
import java.nio.charset.StandardCharsets;

import static org.junit.jupiter.api.Assertions.*;

/**
 * DeepSeekAiResponseInterceptor 单元测试
 */
@DisplayName("DeepSeekAiResponseInterceptor 上游错误捕获测试")
class DeepSeekAiResponseInterceptorTest {

    private AiUpstreamErrorContext upstreamErrorContext;
    private DeepSeekAiResponseInterceptor interceptor;

    @BeforeEach
    void setUp() {
        upstreamErrorContext = new AiUpstreamErrorContext();
        interceptor = new DeepSeekAiResponseInterceptor(upstreamErrorContext);
    }

    @Test
    @DisplayName("T-609-INT-01: HTTP 429 应写入 Context")
    void intercept_http429() throws IOException {
        ClientHttpRequestExecution execution = (request, body) ->
                new MockClientHttpResponse("{\"error\":\"rate limit\"}".getBytes(StandardCharsets.UTF_8),
                        HttpStatus.TOO_MANY_REQUESTS);

        interceptor.intercept(new MockClientHttpRequest(), new byte[0], execution);

        assertTrue(upstreamErrorContext.getOptional().isPresent());
        assertEquals(429, upstreamErrorContext.getOptional().get().httpStatus());
        assertTrue(upstreamErrorContext.getOptional().get().responseBody().contains("rate limit"));
    }

    @Test
    @DisplayName("T-609-INT-02: HTTP 200 不应写入 Context")
    void intercept_http200() throws IOException {
        ClientHttpRequestExecution execution = (request, body) ->
                new MockClientHttpResponse("{\"choices\":[]}".getBytes(StandardCharsets.UTF_8), HttpStatus.OK);

        interceptor.intercept(new MockClientHttpRequest(), new byte[0], execution);

        assertTrue(upstreamErrorContext.getOptional().isEmpty());
    }

    @Test
    @DisplayName("T-609-INT-03: HTTP 503 响应体可重复读取")
    void intercept_http503_buffering() throws IOException {
        byte[] bodyBytes = "{\"error\":{\"message\":\"busy\"}}".getBytes(StandardCharsets.UTF_8);
        ClientHttpRequestExecution execution = (request, body) ->
                new MockClientHttpResponse(bodyBytes, HttpStatus.SERVICE_UNAVAILABLE);

        var response = interceptor.intercept(new MockClientHttpRequest(), new byte[0], execution);

        assertEquals(HttpStatus.SERVICE_UNAVAILABLE, response.getStatusCode());
        assertEquals("{\"error\":{\"message\":\"busy\"}}",
                new String(response.getBody().readAllBytes(), StandardCharsets.UTF_8));
    }
}
