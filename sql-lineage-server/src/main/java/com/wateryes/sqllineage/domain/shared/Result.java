package com.wateryes.sqllineage.domain.shared;

import com.fasterxml.jackson.annotation.JsonInclude;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.time.Instant;

/**
 * 统一响应封装，所有 API 返回使用此结构
 *
 * @param <T> 数据类型
 */
@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
@JsonInclude(JsonInclude.Include.NON_NULL)
public class Result<T> {

    /** 业务状态码 */
    private int code;

    /** 提示消息 */
    private String message;

    /** 数据载荷 */
    private T data;

    /** 时间戳 */
    private long timestamp;

    /**
     * 成功响应
     */
    public static <T> Result<T> success(T data) {
        return Result.<T>builder()
                .code(200)
                .message("success")
                .data(data)
                .timestamp(Instant.now().toEpochMilli())
                .build();
    }

    /**
     * 成功响应（无数据）
     */
    public static <T> Result<T> success() {
        return success(null);
    }

    /**
     * 失败响应
     */
    public static <T> Result<T> error(int code, String message) {
        return Result.<T>builder()
                .code(code)
                .message(message)
                .timestamp(Instant.now().toEpochMilli())
                .build();
    }

    /**
     * 业务异常快速构建
     */
    public static <T> Result<T> error(BizCode bizCode) {
        return error(bizCode.getCode(), bizCode.getMessage());
    }

    /**
     * 参数错误
     */
    public static <T> Result<T> badRequest(String message) {
        return error(400, message);
    }

    /**
     * 服务端错误
     */
    public static <T> Result<T> internalError(String message) {
        return error(500, message);
    }

    /**
     * 未找到
     */
    public static <T> Result<T> notFound(String message) {
        return error(404, message);
    }
}
