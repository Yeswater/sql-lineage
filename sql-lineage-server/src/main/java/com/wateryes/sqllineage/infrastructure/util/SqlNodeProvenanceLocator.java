package com.wateryes.sqllineage.infrastructure.util;

import com.wateryes.sqllineage.domain.lineage.model.LineageTableNode;
import org.springframework.stereotype.Component;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.Optional;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/**
 * SQL 节点溯源定位器——在原始 SQL 文本中定位表/别名节点所属语句与字符区间
 */
@Component
public class SqlNodeProvenanceLocator {

    private static final int SNIPPET_MAX_LEN = 4000;

    private final SqlSplitter sqlSplitter;

    public SqlNodeProvenanceLocator(SqlSplitter sqlSplitter) {
        this.sqlSplitter = sqlSplitter;
    }

    /**
     * 语句在原文中的区间
     */
    public record StatementSpan(int index, String text, int startOffset, int endOffset) {
    }

    /**
     * 节点在 SQL 中的溯源结果
     */
    public record NodeProvenance(
            int statementIndex,
            String sourceSqlSnippet,
            Integer sqlOffsetStart,
            Integer sqlOffsetEnd) {
    }

    /**
     * 构建多语句在原文中的区间列表
     *
     * @param fullSql 完整 SQL 文本
     * @return 语句区间列表（单语句时仅 1 条）
     */
    public List<StatementSpan> buildStatementSpans(String fullSql) {
        if (fullSql == null || fullSql.isBlank()) {
            return List.of();
        }
        List<String> statements = sqlSplitter.split(fullSql);
        if (statements.isEmpty()) {
            return List.of(new StatementSpan(0, fullSql.trim(), 0, fullSql.length()));
        }
        List<StatementSpan> spans = new ArrayList<>();
        int searchFrom = 0;
        for (int i = 0; i < statements.size(); i++) {
            String stmt = statements.get(i);
            int start = locateStatementStart(fullSql, stmt, searchFrom);
            if (start < 0) {
                start = searchFrom;
            }
            int end = Math.min(fullSql.length(), start + stmt.length());
            if (i + 1 < statements.size()) {
                int nextStart = locateStatementStart(fullSql, statements.get(i + 1), end);
                if (nextStart > start) {
                    end = nextStart;
                }
            } else {
                end = fullSql.length();
            }
            spans.add(new StatementSpan(i, stmt, start, end));
            searchFrom = Math.max(searchFrom, end);
        }
        return spans;
    }

    /**
     * 为血缘表节点定位 SQL 溯源信息
     *
     * @param fullSql 分析原始 SQL
     * @param node    表节点
     * @return 溯源结果
     */
    public NodeProvenance locate(String fullSql, LineageTableNode node) {
        if (fullSql == null || fullSql.isBlank() || node == null) {
            return emptyProvenance(fullSql);
        }
        List<StatementSpan> spans = buildStatementSpans(fullSql);
        if (spans.isEmpty()) {
            return emptyProvenance(fullSql);
        }

        Optional<TextMatch> match = findBestMatch(fullSql, node);
        if (match.isEmpty()) {
            StatementSpan first = spans.get(0);
            return new NodeProvenance(
                    0,
                    truncateSnippet(first.text()),
                    null,
                    null);
        }

        TextMatch hit = match.get();
        StatementSpan span = resolveSpan(spans, hit.start());
        return new NodeProvenance(
                span.index(),
                truncateSnippet(span.text()),
                hit.start(),
                hit.end());
    }

    private StatementSpan resolveSpan(List<StatementSpan> spans, int offset) {
        for (StatementSpan span : spans) {
            if (offset >= span.startOffset() && offset < span.endOffset()) {
                return span;
            }
        }
        return spans.get(spans.size() - 1);
    }

    private Optional<TextMatch> findBestMatch(String fullSql, LineageTableNode node) {
        List<TextMatch> candidates = new ArrayList<>();
        if (node.getAlias() != null && !node.getAlias().isBlank()) {
            candidates.addAll(findAliasMatches(fullSql, node.getAlias()));
        }
        if (node.getTableName() != null && !node.getTableName().isBlank()) {
            candidates.addAll(findTableMatches(fullSql, node.getTableName()));
        }
        return candidates.stream()
                .max(Comparator.comparingInt(TextMatch::score));
    }

    private List<TextMatch> findAliasMatches(String sql, String alias) {
        String escaped = Pattern.quote(alias);
        Pattern[] patterns = new Pattern[]{
                Pattern.compile("\\bAS\\s+" + escaped + "\\b", Pattern.CASE_INSENSITIVE),
                Pattern.compile("\\)\\s*" + escaped + "\\b"),
                Pattern.compile(",\\s*" + escaped + "\\b"),
                Pattern.compile("\\b" + escaped + "\\s+AS\\b", Pattern.CASE_INSENSITIVE),
                Pattern.compile("\\b" + escaped + "\\b")
        };
        int[] scores = {100, 95, 80, 75, 40};
        return collectMatches(sql, patterns, scores);
    }

    private List<TextMatch> findTableMatches(String sql, String tableName) {
        String shortName = tableName.contains(".")
                ? tableName.substring(tableName.lastIndexOf('.') + 1)
                : tableName;
        String escapedFull = Pattern.quote(tableName);
        String escapedShort = Pattern.quote(shortName);
        Pattern[] patterns = new Pattern[]{
                Pattern.compile("\\b" + escapedFull + "\\b", Pattern.CASE_INSENSITIVE),
                Pattern.compile("\\b" + escapedShort + "\\b", Pattern.CASE_INSENSITIVE)
        };
        int[] scores = {70, 50};
        return collectMatches(sql, patterns, scores);
    }

    private List<TextMatch> collectMatches(String sql, Pattern[] patterns, int[] scores) {
        List<TextMatch> matches = new ArrayList<>();
        for (int i = 0; i < patterns.length; i++) {
            Matcher matcher = patterns[i].matcher(sql);
            while (matcher.find()) {
                matches.add(new TextMatch(matcher.start(), matcher.end(), scores[i]));
            }
        }
        return matches;
    }

    private int locateStatementStart(String fullSql, String statement, int fromIndex) {
        String normalizedStmt = statement.trim();
        if (normalizedStmt.isEmpty()) {
            return -1;
        }
        int direct = fullSql.indexOf(normalizedStmt, fromIndex);
        if (direct >= 0) {
            return direct;
        }
        String prefix = normalizedStmt.substring(0, Math.min(48, normalizedStmt.length())).trim();
        if (prefix.length() >= 8) {
            return fullSql.indexOf(prefix, fromIndex);
        }
        return -1;
    }

    private NodeProvenance emptyProvenance(String fullSql) {
        String snippet = fullSql != null ? truncateSnippet(fullSql.trim()) : "";
        return new NodeProvenance(0, snippet, null, null);
    }

    private String truncateSnippet(String text) {
        if (text == null) {
            return "";
        }
        String trimmed = text.trim();
        if (trimmed.length() <= SNIPPET_MAX_LEN) {
            return trimmed;
        }
        return trimmed.substring(0, SNIPPET_MAX_LEN);
    }

    private record TextMatch(int start, int end, int score) {
    }
}
