package com.wateryes.sqllineage.infrastructure.util;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Component;

import java.util.ArrayList;
import java.util.List;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/**
 * 存储过程解析器——从存储过程文本中提取内部 SQL 语句
 * <p>
 * 支持提取以下关键字开头的 SQL：SELECT、INSERT、UPDATE、DELETE、MERGE、WITH、CREATE、DROP、ALTER、TRUNCATE、CALL、EXEC。
 * 自动忽略单行注释（--）、多行注释以及字符串字面量中的关键字。
 * </p>
 *
 * @author wateryes
 */
@Component
public class ProcedureParser {

    private static final Logger log = LoggerFactory.getLogger(ProcedureParser.class);

    /** 单行注释正则 */
    private static final Pattern SINGLE_LINE_COMMENT = Pattern.compile("--[^\n\r]*");

    /** 多行注释正则 */
    private static final Pattern MULTI_LINE_COMMENT = Pattern.compile("/\\*[\\s\\S]*?\\*/");

    /** 字符串字面量（单引号内容） */
    private static final Pattern STRING_LITERAL = Pattern.compile("'[^']*'");

    /** SQL 关键字匹配（作为单词边界识别） */
    private static final Pattern SQL_KEYWORD = Pattern.compile(
            "\\b(SELECT|INSERT\\s+(?:INTO\\s+)?|UPDATE|DELETE\\s+FROM|MERGE\\s+INTO|WITH|"
                    + "CREATE\\s+(?:TABLE|VIEW|INDEX|OR\\s+REPLACE\\s+(?:VIEW|PROCEDURE|FUNCTION)|"
                    + "TEMPORARY\\s+TABLE|MATERIALIZED\\s+VIEW)\\s+|"
                    + "DROP\\s+(?:TABLE|VIEW|INDEX|PROCEDURE|FUNCTION|TRIGGER)|"
                    + "ALTER\\s+(?:TABLE|VIEW|INDEX|PROCEDURE|FUNCTION)|"
                    + "TRUNCATE\\s+TABLE|CALL|EXEC(?:UTE)?)\\b",
            Pattern.CASE_INSENSITIVE);

    /** 占位符，用于保护字符串和注释被替换后的位置 */
    private static final String PLACEHOLDER_PREFIX = "\u0000SQL_PH_";

    /**
     * 从存储过程文本中提取所有 SQL 语句
     *
     * @param procedureText 存储过程文本
     * @return 提取到的 SQL 语句列表（已去除首尾空白）
     */
    public List<String> extractSqlStatements(String procedureText) {
        if (procedureText == null || procedureText.isBlank()) {
            return List.of();
        }

        // 1. 移除注释
        String noComments = removeComments(procedureText);

        // 2. 用占位符替换字符串字面量，避免其中的关键字被误识别
        List<String> stringLiterals = new ArrayList<>();
        String placeholderReplaced = replaceStringLiterals(noComments, stringLiterals);

        // 3. 按行处理，保留有 SQL 关键字的行
        List<String> rawStatements = extractByKeyword(placeholderReplaced);

        // 4. 恢复字符串字面量
        List<String> result = restoreStringLiterals(rawStatements, stringLiterals);

        log.debug("存储过程解析完成: 原始长度={} chars, 提取出 {} 条 SQL 语句", procedureText.length(), result.size());
        return result;
    }

    /**
     * 移除 SQL 文本中的注释
     */
    private String removeComments(String sql) {
        // 先移除多行注释
        String result = MULTI_LINE_COMMENT.matcher(sql).replaceAll(" ");
        // 移除单行注释
        result = SINGLE_LINE_COMMENT.matcher(result).replaceAll(" ");
        return result;
    }

    /**
     * 将字符串字面量替换为占位符，并将原文保存到列表中
     *
     * @return 替换后的文本
     */
    private String replaceStringLiterals(String sql, List<String> literals) {
        StringBuffer sb = new StringBuffer();
        Matcher matcher = STRING_LITERAL.matcher(sql);
        int index = 0;
        while (matcher.find()) {
            literals.add(matcher.group());
            matcher.appendReplacement(sb, Matcher.quoteReplacement(PLACEHOLDER_PREFIX + index++));
        }
        matcher.appendTail(sb);
        return sb.toString();
    }

    /**
     * 通过关键字匹配提取 SQL 语句
     * <p>
     * 对每一行进行扫描，匹配以 SQL 关键字开头的内容，处理括号嵌套以正确识别语句结束位置。
     * </p>
     */
    private List<String> extractByKeyword(String text) {
        List<String> statements = new ArrayList<>();
        Matcher keywordMatcher = SQL_KEYWORD.matcher(text);

        int lastEnd = 0;
        while (keywordMatcher.find()) {
            int stmtStart = keywordMatcher.start();

            // 跳过已经被前一条语句覆盖的关键字匹配（例如 CREATE FUNCTION 内部的 INSERT/SELECT）
            if (stmtStart < lastEnd) {
                continue;
            }

            // 从关键字位置开始，找到语句的结束位置
            int stmtEnd = findStatementEnd(text, keywordMatcher.end());

            String statement = text.substring(stmtStart, stmtEnd).trim();
            if (!statement.isEmpty()) {
                // 确保以分号结束
                if (!statement.endsWith(";")) {
                    statement = statement + ";";
                }
                statements.add(statement);
            }

            lastEnd = stmtEnd;
        }

        return statements;
    }

    /**
     * 查找 SQL 语句的结束位置
     * <p>
     * 从内容起始位置开始，跟踪括号嵌套深度和 BEGIN/END 块，找到匹配的语句终止点（分号或文本结束）。
     * </p>
     */
    private int findStatementEnd(String text, int fromIndex) {
        int parenDepth = 0;
        boolean inSingleQuote = false;

        for (int i = fromIndex; i < text.length(); i++) {
            char c = text.charAt(i);

            if (inSingleQuote) {
                if (c == '\'') {
                    inSingleQuote = false;
                }
                continue;
            }

            switch (c) {
                case '\'':
                    inSingleQuote = true;
                    break;
                case '(':
                    parenDepth++;
                    break;
                case ')':
                    parenDepth--;
                    break;
                case ';':
                    if (parenDepth == 0) {
                        return i + 1; // 包含分号
                    }
                    break;
                default:
                    break;
            }
        }

        return text.length();
    }

    /**
     * 将占位符恢复为原始字符串字面量
     */
    private List<String> restoreStringLiterals(List<String> statements, List<String> literals) {
        List<String> result = new ArrayList<>();
        for (String stmt : statements) {
            String restored = stmt;
            for (int i = literals.size() - 1; i >= 0; i--) {
                restored = restored.replace(PLACEHOLDER_PREFIX + i, literals.get(i));
            }
            result.add(restored);
        }
        return result;
    }
}
