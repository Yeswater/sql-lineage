package com.wateryes.sqllineage.infrastructure.util;

import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.util.HexFormat;
import java.util.regex.Pattern;

/**
 * SQL 规范化工具——对 SQL 文本进行格式化清洗后计算 MD5，用于去重判断。
 * <p>
 * 清洗规则：
 * <ol>
 *   <li>统一换行符为单个空格</li>
 *   <li>移除单行注释（-- 开头）和多行注释（&#47;* ... *&#47;）</li>
 *   <li>将连续空白字符压缩为单个空格</li>
 *   <li>去除首尾空白</li>
 *   <li>统一转为大写（可选，默认不开启）</li>
 * </ol>
 *
 * @author wateryes
 */
public final class SqlNormalizer {

    /** 单行注释正则：匹配 -- 开头的注释 */
    private static final Pattern SINGLE_LINE_COMMENT = Pattern.compile("--[^\n\r]*");

    /** 多行注释正则：匹配 &#47;* ... *&#47; */
    private static final Pattern MULTI_LINE_COMMENT = Pattern.compile("/\\*[\\s\\S]*?\\*/");

    /** 连续空白字符正则 */
    private static final Pattern MULTIPLE_SPACES = Pattern.compile("\\s+");

    private SqlNormalizer() {
        // 工具类禁止实例化
    }

    /**
     * 清洗并规范化 SQL 文本，用于生成一致的 MD5
     *
     * @param sqlText 原始 SQL 文本
     * @return 规范化后的 SQL 文本
     */
    public static String normalize(String sqlText) {
        if (sqlText == null || sqlText.isBlank()) {
            return "";
        }

        // 1. 移除多行注释
        String cleaned = MULTI_LINE_COMMENT.matcher(sqlText).replaceAll(" ");

        // 2. 移除单行注释
        cleaned = SINGLE_LINE_COMMENT.matcher(cleaned).replaceAll(" ");

        // 3. 将换行符和制表符等统一替换为空格，再压缩连续空白
        cleaned = MULTIPLE_SPACES.matcher(cleaned).replaceAll(" ");

        // 4. 去除首尾空白
        cleaned = cleaned.trim();

        // 5. 去除末尾分号后可能的多余空格
        cleaned = cleaned.replaceAll("\\s*;\\s*$", ";").trim();

        return cleaned;
    }

    /**
     * 计算规范化后 SQL 文本的 MD5 值
     *
     * @param sqlText 原始 SQL 文本
     * @return MD5 十六进制字符串
     */
    public static String md5(String sqlText) {
        String normalized = normalize(sqlText);
        try {
            MessageDigest md = MessageDigest.getInstance("MD5");
            byte[] digest = md.digest(normalized.getBytes(StandardCharsets.UTF_8));
            return HexFormat.of().formatHex(digest);
        } catch (NoSuchAlgorithmException e) {
            // MD5 算法必定可用，仅作防御
            throw new IllegalStateException("MD5 算法不可用", e);
        }
    }

    /**
     * 同时获取规范化文本和 MD5，避免重复计算
     *
     * @param sqlText 原始 SQL 文本
     * @return 包含规范化文本和 MD5 的结果
     */
    public static NormalizedSql normalizeAndHash(String sqlText) {
        String normalized = normalize(sqlText);
        String md5 = md5(sqlText); // 内部会再次 normalize，但这是为了保持 API 简洁
        return new NormalizedSql(normalized, md5);
    }

    /**
     * 规范化结果
     */
    public record NormalizedSql(String normalized, String md5) {
    }
}
