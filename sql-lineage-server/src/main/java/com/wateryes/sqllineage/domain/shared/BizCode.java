package com.wateryes.sqllineage.domain.shared;

/**
 * 业务状态码枚举
 *
 * @author wateryes
 */
public enum BizCode {

    /** 成功 */
    SUCCESS(200, "success"),

    /* ---------- 通用错误 4xx ---------- */
    /** 参数错误 */
    BAD_REQUEST(400, "请求参数错误"),

    /** 未授权 */
    UNAUTHORIZED(401, "未授权"),

    /** 禁止访问 */
    FORBIDDEN(403, "禁止访问"),

    /** 资源不存在 */
    NOT_FOUND(404, "资源不存在"),

    /** 请求频率过高 */
    TOO_MANY_REQUESTS(429, "请求过于频繁"),

    /* ---------- Excel 相关错误 ---------- */
    /** 文件格式错误 */
    EXCEL_FORMAT_ERROR(4100, "文件格式错误，仅支持 .xlsx / .xls"),

    /** Sheet 不存在 */
    SHEET_NOT_FOUND(4101, "指定的 Sheet 不存在"),

    /** Excel 为空 */
    EXCEL_EMPTY(4102, "Excel 文件为空"),

    /** 解析失败 */
    EXCEL_PARSE_ERROR(4103, "Excel 解析失败"),

    /* ---------- 血缘分析相关错误 ---------- */
    /** AI 调用失败 */
    AI_CALL_FAILED(4200, "AI 血缘分析调用失败"),

    /** AI 返回格式异常 */
    AI_RESPONSE_PARSE_ERROR(4201, "AI 返回结果解析失败"),

    /** SQL 为空 */
    SQL_EMPTY(4202, "SQL 语句不能为空"),

    /** AI 调用超时 */
    AI_TIMEOUT(4203, "AI 调用超时"),

    /** 参数错误（带具体说明） */
    PARAM_ERROR(4001, "参数错误"),

    /** 重复的 SQL 语句 */
    DUPLICATE_SQL(4204, "重复的 SQL 语句"),

    /** 任务不存在 */
    TASK_NOT_FOUND(4205, "任务不存在"),

    /** 错误日志不存在 */
    ERROR_LOG_NOT_FOUND(4206, "错误日志不存在"),

    /* ---------- 服务端错误 5xx ---------- */
    /** 内部错误 */
    INTERNAL_ERROR(500, "服务器内部错误"),

    /** 第三方服务不可用 */
    SERVICE_UNAVAILABLE(503, "第三方服务不可用");

    private final int code;
    private final String message;

    BizCode(int code, String message) {
        this.code = code;
        this.message = message;
    }

    public int getCode() {
        return code;
    }

    public String getMessage() {
        return message;
    }
}
