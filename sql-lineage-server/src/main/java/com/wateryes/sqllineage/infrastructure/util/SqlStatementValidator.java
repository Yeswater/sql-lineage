package com.wateryes.sqllineage.infrastructure.util;

import java.util.regex.Pattern;

/**
 * SQL 语句有效性校验——过滤装饰分隔线、错误信息等非 SQL 文本
 */
public final class SqlStatementValidator {

    /** 仅由分隔符字符组成的行（如 --------） */
    private static final Pattern DECORATIVE_SEPARATOR = Pattern.compile("^[-=_/*\\s]+;?$");

    /** 典型异常/解析错误文案 */
    private static final Pattern ERROR_LIKE = Pattern.compile(
            "AI 返回结果解析失败|Cannot construct instance|BusinessException|java\\.lang\\.",
            Pattern.CASE_INSENSITIVE);

    private SqlStatementValidator() {
    }

    /**
     * 是否为装饰性分隔线（非 SQL）
     */
    public static boolean isDecorativeSeparator(String text) {
        if (text == null || text.isBlank()) {
            return true;
        }
        String normalized = text.trim();
        if (normalized.endsWith(";")) {
            normalized = normalized.substring(0, normalized.length() - 1).trim();
        }
        return normalized.isEmpty() || DECORATIVE_SEPARATOR.matcher(normalized).matches();
    }

    /**
     * 是否像异常/错误信息而非 SQL
     */
    public static boolean looksLikeErrorMessage(String text) {
        if (text == null || text.isBlank()) {
            return false;
        }
        return ERROR_LIKE.matcher(text).find();
    }

    /**
     * 是否像可分析的 SQL 语句
     */
    public static boolean isLikelySql(String text) {
        if (text == null || text.isBlank()) {
            return false;
        }
        if (isDecorativeSeparator(text) || looksLikeErrorMessage(text)) {
            return false;
        }
        String normalized = text.trim();
        return normalized.length() >= 6;
    }
}
