package com.wateryes.sqllineage.domain.lineage;

import com.wateryes.sqllineage.domain.lineage.model.SqlComplexityTier;

import java.util.regex.Pattern;

/**
 * SQL 复杂度规则分类器（纯规则，非 ML）
 */
public final class SqlComplexityClassifier {

    private static final Pattern CTE_PATTERN = Pattern.compile("\\bWITH\\s+", Pattern.CASE_INSENSITIVE);
    private static final Pattern SUBQUERY_PATTERN = Pattern.compile("\\(\\s*SELECT\\s+", Pattern.CASE_INSENSITIVE);
    private static final Pattern JOIN_PATTERN = Pattern.compile("\\bJOIN\\b", Pattern.CASE_INSENSITIVE);

    private SqlComplexityClassifier() {
    }

    /**
     * 对 SQL 进行复杂度分级
     *
     * @param sqlText 原始或规范化 SQL
     * @return SIMPLE 或 COMPLEX
     */
    public static SqlComplexityTier classify(String sqlText) {
        if (sqlText == null || sqlText.isBlank()) {
            return SqlComplexityTier.SIMPLE;
        }
        String normalized = sqlText.trim();
        int lineCount = normalized.split("\\R").length;
        int joinCount = countMatches(JOIN_PATTERN, normalized);

        if (lineCount > 3) {
            return SqlComplexityTier.COMPLEX;
        }
        if (CTE_PATTERN.matcher(normalized).find()) {
            return SqlComplexityTier.COMPLEX;
        }
        if (SUBQUERY_PATTERN.matcher(normalized).find()) {
            return SqlComplexityTier.COMPLEX;
        }
        if (joinCount > 2) {
            return SqlComplexityTier.COMPLEX;
        }
        String upper = normalized.toUpperCase();
        if (upper.contains("UNION") || upper.contains("WINDOW ") || upper.contains("OVER(")) {
            return SqlComplexityTier.COMPLEX;
        }
        return SqlComplexityTier.SIMPLE;
    }

    /**
     * 生成分类原因说明（供流程日志展示）
     */
    public static String explainReason(String sqlText, SqlComplexityTier tier) {
        if (tier == SqlComplexityTier.SIMPLE) {
            return "规则判定为简单 SQL：单行/少 JOIN、无 CTE/子查询，可走 PARSER_ONLY 降本";
        }
        SqlComplexityTier detected = classify(sqlText);
        if (detected == SqlComplexityTier.COMPLEX) {
            if (sqlText != null && CTE_PATTERN.matcher(sqlText).find()) {
                return "含 CTE（WITH），判定为复杂 SQL，走 HYBRID";
            }
            if (sqlText != null && SUBQUERY_PATTERN.matcher(sqlText).find()) {
                return "含子查询，判定为复杂 SQL，走 HYBRID";
            }
            int joins = sqlText != null ? countMatches(JOIN_PATTERN, sqlText) : 0;
            if (joins > 2) {
                return "JOIN 数=" + joins + " 超过阈值，判定为复杂 SQL，走 HYBRID";
            }
        }
        return "规则判定为复杂 SQL，走 HYBRID";
    }

    private static int countMatches(Pattern pattern, String text) {
        int count = 0;
        var matcher = pattern.matcher(text);
        while (matcher.find()) {
            count++;
        }
        return count;
    }
}
