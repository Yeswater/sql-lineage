package com.wateryes.sqllineage.infrastructure.util;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Component;

import java.io.*;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.util.ArrayList;
import java.util.List;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/**
 * SQL 拆分工具——将包含多条 SQL 语句的文本按分号拆分为独立语句
 * <p>
 * 支持：
 * <ul>
 *   <li>按 {@code ;} 分割多条 SQL 语句</li>
 *   <li>忽略纯注释行（{@code --} 单行注释和 {@code /* ... *&#47;} 多行注释）</li>
 *   <li>保留 DDL（如 {@code DROP TABLE IF EXISTS}）等语句</li>
 *   <li>跳过空语句</li>
 * </ul>
 *
 * @author wateryes
 */
@Component
public class SqlSplitter {

    private static final Logger log = LoggerFactory.getLogger(SqlSplitter.class);

    /** 单行注释正则 */
    private static final Pattern SINGLE_LINE_COMMENT = Pattern.compile("--[^\n\r]*");

    /** 多行注释正则 */
    private static final Pattern MULTI_LINE_COMMENT = Pattern.compile("/\\*[\\s\\S]*?\\*/");

    /** 纯空白行（含注释被移除后的空行） */
    private static final Pattern BLANK_LINE = Pattern.compile("^\\s*$");

    /**
     * 拆分 SQL 文本为独立的 SQL 语句列表
     *
     * @param sqlContent SQL 文本内容
     * @return 非空 SQL 语句列表
     */
    public List<String> split(String sqlContent) {
        if (sqlContent == null || sqlContent.isBlank()) {
            return List.of();
        }

        // 1. 移除注释行
        String cleaned = removeComments(sqlContent);

        // 2. 按分号分割
        String[] rawStatements = cleaned.split(";");

        // 3. 过滤空语句并整理
        List<String> result = new ArrayList<>();
        for (String raw : rawStatements) {
            String trimmed = raw.trim();
            if (trimmed.isEmpty()) {
                continue;
            }
            String statement = trimmed + ";";
            if (SqlStatementValidator.isDecorativeSeparator(statement)) {
                log.debug("跳过装饰分隔线: {}", truncateForLog(statement));
                continue;
            }
            result.add(statement);
        }

        log.debug("SQL 拆分完成: 原始长度={} chars, 拆分出 {} 条语句", sqlContent.length(), result.size());
        return result;
    }

    private static String truncateForLog(String text) {
        return text.length() <= 40 ? text : text.substring(0, 40) + "...";
    }

    /**
     * 从文件中读取并拆分 SQL 语句
     *
     * @param file SQL 文件
     * @return 非空 SQL 语句列表
     * @throws IOException 文件读取异常
     */
    public List<String> split(File file) throws IOException {
        String content = Files.readString(file.toPath(), StandardCharsets.UTF_8);
        return split(content);
    }

    /**
     * 从 InputStream 中读取并拆分 SQL 语句
     *
     * @param inputStream SQL 文件输入流
     * @return 非空 SQL 语句列表
     * @throws IOException 读取异常
     */
    public List<String> split(InputStream inputStream) throws IOException {
        String content = new String(inputStream.readAllBytes(), StandardCharsets.UTF_8);
        return split(content);
    }

    /**
     * 移除 SQL 文本中的注释行
     *
     * @param sql 原始 SQL 文本
     * @return 移除注释后的文本
     */
    private String removeComments(String sql) {
        // 先移除多行注释
        String result = MULTI_LINE_COMMENT.matcher(sql).replaceAll("");

        // 移除单行注释
        result = SINGLE_LINE_COMMENT.matcher(result).replaceAll("");

        return result;
    }
}
