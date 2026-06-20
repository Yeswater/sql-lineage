package com.wateryes.sqllineage.infrastructure.ai;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.http.HttpRequest;
import org.springframework.http.client.ClientHttpRequestExecution;
import org.springframework.http.client.ClientHttpRequestInterceptor;
import org.springframework.http.client.ClientHttpResponse;
import org.springframework.stereotype.Component;
import org.springframework.util.StreamUtils;

import java.io.IOException;
import java.nio.charset.StandardCharsets;

/**
 * DeepSeek / OpenAI 兼容 API 响应拦截器——在 Spring AI 反序列化前记录上游 HTTP 错误
 */
@Component
public class DeepSeekAiResponseInterceptor implements ClientHttpRequestInterceptor {

    private static final Logger log = LoggerFactory.getLogger(DeepSeekAiResponseInterceptor.class);

    private static final int LOG_BODY_MAX_LEN = 800;

    private final AiUpstreamErrorContext upstreamErrorContext;

    public DeepSeekAiResponseInterceptor(AiUpstreamErrorContext upstreamErrorContext) {
        this.upstreamErrorContext = upstreamErrorContext;
    }

    @Override
    public ClientHttpResponse intercept(HttpRequest request, byte[] body, ClientHttpRequestExecution execution)
            throws IOException {
        upstreamErrorContext.clear();
        ClientHttpResponse response = execution.execute(request, body);
        if (!response.getStatusCode().isError()) {
            return response;
        }

        byte[] responseBytes = StreamUtils.copyToByteArray(response.getBody());
        String responseBody = new String(responseBytes, StandardCharsets.UTF_8);
        int httpStatus = response.getStatusCode().value();
        upstreamErrorContext.set(httpStatus, responseBody);
        log.warn("DeepSeek 上游响应异常: method={}, uri={}, HTTP {}, body={}",
                request.getMethod(), request.getURI(), httpStatus, truncate(responseBody, LOG_BODY_MAX_LEN));
        return new BufferedClientHttpResponse(response, responseBytes);
    }

    private String truncate(String text, int maxLen) {
        if (text == null) {
            return "";
        }
        return text.length() <= maxLen ? text : text.substring(0, maxLen) + "...";
    }

    /**
     * 可重复读取响应体的包装器
     */
    private static final class BufferedClientHttpResponse implements ClientHttpResponse {

        private final ClientHttpResponse delegate;
        private final byte[] body;

        private BufferedClientHttpResponse(ClientHttpResponse delegate, byte[] body) {
            this.delegate = delegate;
            this.body = body;
        }

        @Override
        public org.springframework.http.HttpStatusCode getStatusCode() throws IOException {
            return delegate.getStatusCode();
        }

        @Override
        public String getStatusText() throws IOException {
            return delegate.getStatusText();
        }

        @Override
        public void close() {
            delegate.close();
        }

        @Override
        public java.io.InputStream getBody() {
            return new java.io.ByteArrayInputStream(body);
        }

        @Override
        public org.springframework.http.HttpHeaders getHeaders() {
            return delegate.getHeaders();
        }
    }
}
