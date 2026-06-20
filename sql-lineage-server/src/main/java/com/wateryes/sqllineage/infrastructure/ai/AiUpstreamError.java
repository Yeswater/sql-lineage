package com.wateryes.sqllineage.infrastructure.ai;

/**
 * DeepSeek 上游 HTTP 错误快照
 *
 * @param httpStatus   HTTP 状态码
 * @param responseBody 上游原始响应体
 */
public record AiUpstreamError(int httpStatus, String responseBody) {
}
