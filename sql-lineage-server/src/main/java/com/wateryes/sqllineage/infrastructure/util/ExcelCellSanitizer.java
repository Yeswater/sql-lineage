package com.wateryes.sqllineage.infrastructure.util;

/**
 * Excel 单元格内容消毒——防止 WPS/Excel 将用户内容识别为公式
 */
public final class ExcelCellSanitizer {

    private ExcelCellSanitizer() {
    }

    /**
     * 转义可能被识别为公式的字符串（首字符为 = + - @ 等时前缀单引号）
     *
     * @param value 原始值
     * @return 安全字符串；null 返回空串
     */
    public static String sanitize(String value) {
        if (value == null || value.isEmpty()) {
            return value == null ? "" : value;
        }
        char first = value.charAt(0);
        if (first == '=' || first == '+' || first == '-' || first == '@'
                || first == '\t' || first == '\r') {
            return "'" + value;
        }
        return value;
    }
}
