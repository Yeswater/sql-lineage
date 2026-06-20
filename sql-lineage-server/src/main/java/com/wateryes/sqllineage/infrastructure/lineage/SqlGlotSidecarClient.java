package com.wateryes.sqllineage.infrastructure.lineage;

import com.fasterxml.jackson.core.type.TypeReference;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.wateryes.sqllineage.application.lineage.LineageConfidenceSupport;
import com.wateryes.sqllineage.application.lineage.LineagePersistenceSupport;
import com.wateryes.sqllineage.application.lineage.port.ParserPort;
import com.wateryes.sqllineage.domain.lineage.model.LineageRelation;
import com.wateryes.sqllineage.domain.lineage.model.LineageTableNode;
import com.wateryes.sqllineage.domain.lineage.model.ParsedASTNode;
import com.wateryes.sqllineage.domain.lineage.model.ParsedASTNode.SourceTable;
import com.wateryes.sqllineage.domain.lineage.model.ParsedASTNode.TargetTable;
import com.wateryes.sqllineage.domain.lineage.model.SqlLineageResult;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.stereotype.Component;

import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.time.Duration;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.Map;

/**
 * SQLGlot Sidecar 客户端——通过 HTTP 调用 SQLGlot Sidecar Python 服务执行血缘分析
 * <p>
 * 当配置 sqlglot.sidecar.enabled=true 时激活，替代 JSqlParserAdapter 处理复杂 SQL。
 * 支持 30+ 方言（PostgreSQL、MySQL、SparkSQL、BigQuery、Hive 等）。
 * </p>
 *
 * @author wateryes
 */
@Component
@ConditionalOnProperty(name = "sqlglot.sidecar.enabled", havingValue = "true", matchIfMissing = false)
public class SqlGlotSidecarClient implements ParserPort {

    private static final Logger log = LoggerFactory.getLogger(SqlGlotSidecarClient.class);

    private final ObjectMapper objectMapper;
    private final HttpClient httpClient;
    private final int requestTimeoutMs;

    /** Sidecar 基础 URL */
    @Value("${sqlglot.sidecar.url:http://localhost:8081}")
    private String sidecarUrl;

    /**
     * 构造 Sidecar HTTP 客户端（使用 JDK HttpClient，避免 RestClient 请求体序列化问题）
     *
     * @param objectMapper     Spring 注入的 JSON 序列化器
     * @param requestTimeoutMs 请求超时（毫秒）
     */
    public SqlGlotSidecarClient(@Autowired ObjectMapper objectMapper,
                                @Value("${sqlglot.sidecar.timeout:30000}") int requestTimeoutMs) {
        this.objectMapper = objectMapper;
        this.requestTimeoutMs = requestTimeoutMs;
        this.httpClient = HttpClient.newBuilder()
                .version(HttpClient.Version.HTTP_1_1)
                .connectTimeout(Duration.ofMillis(requestTimeoutMs))
                .build();
    }

    @Override
    public ParsedASTNode parse(String sql, String dialect) {
        Map<String, Object> response = callSidecarParse(sql, dialect);
        return convertToParsedASTNode(response, sql);
    }

    /**
     * 调用 Sidecar 获取完整血缘结果（表 + 字段关系），供实时分析等低延迟场景使用
     *
     * @param sql     SQL 文本
     * @param dialect 方言
     * @return 血缘分析结果（未持久化）
     */
    public SqlLineageResult analyzeLineage(String sql, String dialect) {
        Map<String, Object> response = callSidecarParse(sql, dialect);
        return convertToSqlLineageResult(response, sql);
    }

    private Map<String, Object> callSidecarParse(String sql, String dialect) {
        long start = System.currentTimeMillis();
        try {
            SidecarParseRequest requestBody = new SidecarParseRequest(
                    sql,
                    dialect != null ? normalizeDialect(dialect) : "postgres",
                    Collections.emptyMap()
            );
            // 显式序列化为 JSON 字节，避免 RestClient 对 Map 类型 body 偶发未写出请求体（Sidecar 422）
            byte[] jsonBody = objectMapper.writeValueAsBytes(requestBody);
            HttpRequest httpRequest = HttpRequest.newBuilder()
                    .uri(URI.create(sidecarUrl + "/parse"))
                    .timeout(Duration.ofMillis(requestTimeoutMs))
                    .header("Content-Type", "application/json")
                    .POST(HttpRequest.BodyPublishers.ofByteArray(jsonBody))
                    .build();
            HttpResponse<String> httpResponse = httpClient.send(httpRequest, HttpResponse.BodyHandlers.ofString());
            if (httpResponse.statusCode() >= 400) {
                throw new RuntimeException("HTTP " + httpResponse.statusCode() + ": " + httpResponse.body());
            }
            Map<String, Object> response = objectMapper.readValue(
                    httpResponse.body(), new TypeReference<>() {});

            long elapsed = System.currentTimeMillis() - start;
            log.info("SQLGlot Sidecar 解析完成: dialect={}, sqlLen={}, elapsed={}ms", dialect, sql.length(), elapsed);
            return response;
        } catch (Exception e) {
            long elapsed = System.currentTimeMillis() - start;
            log.warn("SQLGlot Sidecar 调用失败: dialect={}, elapsed={}ms, error={}", dialect, elapsed, e.getMessage());
            throw new RuntimeException("SQLGlot Sidecar 解析失败: " + e.getMessage(), e);
        }
    }

    @Override
    public boolean canHandle(String sql, String dialect) {
        // SQLGlot 支持所有方言，优先处理非 PostgreSQL 方言
        if (dialect != null && !"postgresql".equalsIgnoreCase(dialect)
                && !"postgres".equalsIgnoreCase(dialect)) {
            return true;
        }
        // 对 PostgreSQL 也处理复杂 SQL（多语句、CTE、MERGE 等）
        String trimmed = sql.trim().toUpperCase();
        return trimmed.contains(";")
                || trimmed.startsWith("WITH")
                || trimmed.startsWith("MERGE")
                || trimmed.startsWith("CREATE")
                || trimmed.contains("UNION ALL")
                || trimmed.contains("UNION")
                || sql.length() > 500;
    }

    /**
     * Sidecar /parse 请求体
     *
     * @param sql      SQL 文本
     * @param dialect  方言
     * @param metadata 可选 schema 元数据
     */
    private record SidecarParseRequest(String sql, String dialect, Map<String, Object> metadata) {
    }

    /**
     * 规范化方言名称为 SQLGlot 可识别的格式
     */
    private String normalizeDialect(String dialect) {
        if (dialect == null) return "postgres";
        return switch (dialect.toLowerCase()) {
            case "postgresql" -> "postgres";
            case "sparksql" -> "spark";
            case "prestodb", "trino" -> "presto";
            case "mssql", "sqlserver" -> "tsql";
            default -> dialect.toLowerCase();
        };
    }

    /**
     * 将 Sidecar JSON 响应转换为 SqlLineageResult
     */
    @SuppressWarnings("unchecked")
    private SqlLineageResult convertToSqlLineageResult(Map<String, Object> response, String originalSql) {
        String stmtType = detectStatementType(originalSql);
        List<LineageTableNode> sourceTables = new ArrayList<>();
        List<LineageTableNode> targetTables = new ArrayList<>();
        List<LineageRelation> relations = new ArrayList<>();

        if (response != null) {
            Map<String, Object> tables = (Map<String, Object>) response.get("tables");
            if (tables != null) {
                sourceTables.addAll(mapTableNodes((List<Map<String, Object>>) tables.get("sourceTables"), "SOURCE"));
                targetTables.addAll(mapTableNodes((List<Map<String, Object>>) tables.get("targetTables"), "TARGET"));
            }
            List<Map<String, Object>> columns = (List<Map<String, Object>>) response.get("columns");
            if (columns != null) {
                for (Map<String, Object> col : columns) {
                    LineageRelation relation = LineageRelation.builder()
                            .sourceTable(readString(col, "sourceTable"))
                            .sourceColumn(readString(col, "sourceColumn"))
                            .targetTable(readString(col, "targetTable"))
                            .targetColumn(readString(col, "targetColumn"))
                            .relationType(readString(col, "relationType", "DIRECT"))
                            .build();
                    if (LineagePersistenceSupport.isPersistable(relation)) {
                        relations.add(relation);
                    }
                }
            }
        }

        String sidecarConfidence = response != null ? (String) response.get("confidence") : null;
        String mappedConfidence = LineageConfidenceSupport.mapSidecarConfidence(sidecarConfidence);

        return SqlLineageResult.builder()
                .originalSql(originalSql)
                .summary("SQLGlot 引擎分析: " + stmtType)
                .sqlType(mapSqlType(stmtType))
                .sourceTables(sourceTables.isEmpty() ? null : sourceTables)
                .targetTables(targetTables.isEmpty() ? null : targetTables)
                .relations(relations.isEmpty() ? null : relations)
                .confidence(mappedConfidence)
                .parseSource("parser")
                .build();
    }

    private List<LineageTableNode> mapTableNodes(List<Map<String, Object>> tableList, String type) {
        if (tableList == null || tableList.isEmpty()) {
            return List.of();
        }
        List<LineageTableNode> nodes = new ArrayList<>();
        for (Map<String, Object> t : tableList) {
            nodes.add(LineageTableNode.builder()
                    .tableName((String) t.getOrDefault("tableName", ""))
                    .alias((String) t.getOrDefault("alias", ""))
                    .type(type)
                    .build());
        }
        return nodes;
    }

    private String mapSqlType(String statementType) {
        return switch (statementType) {
            case "INSERT", "UPDATE", "DELETE" -> "DML";
            case "CREATE", "ALTER", "DROP", "TRUNCATE" -> "DDL";
            default -> "DQL";
        };
    }

    /**
     * 将 Sidecar JSON 响应转换为统一的 ParsedASTNode
     */
    @SuppressWarnings("unchecked")
    private ParsedASTNode convertToParsedASTNode(Map<String, Object> response, String originalSql) {
        List<SourceTable> sourceTables = new ArrayList<>();
        List<TargetTable> targetTables = new ArrayList<>();

        if (response != null) {
            Map<String, Object> tables = (Map<String, Object>) response.get("tables");
            if (tables != null) {
                // 解析源表
                List<Map<String, Object>> sourceList = (List<Map<String, Object>>) tables.get("sourceTables");
                if (sourceList != null) {
                    for (Map<String, Object> t : sourceList) {
                        sourceTables.add(SourceTable.builder()
                                .tableName((String) t.getOrDefault("tableName", ""))
                                .alias((String) t.getOrDefault("alias", ""))
                                .build());
                    }
                }
                // 解析目标表
                List<Map<String, Object>> targetList = (List<Map<String, Object>>) tables.get("targetTables");
                if (targetList != null) {
                    for (Map<String, Object> t : targetList) {
                        targetTables.add(TargetTable.builder()
                                .tableName((String) t.getOrDefault("tableName", ""))
                                .alias((String) t.getOrDefault("alias", ""))
                                .build());
                    }
                }
            }
        }

        return ParsedASTNode.builder()
                .sourceTables(sourceTables)
                .targetTables(targetTables)
                .originalSql(originalSql)
                .statementType(detectStatementType(originalSql))
                .build();
    }

    /**
     * 从 SQL 文本推断语句类型
     */
    private String detectStatementType(String sql) {
        String trimmed = sql.trim().toUpperCase();
        if (trimmed.startsWith("SELECT") || trimmed.startsWith("WITH")) return "SELECT";
        if (trimmed.startsWith("INSERT")) return "INSERT";
        if (trimmed.startsWith("UPDATE")) return "UPDATE";
        if (trimmed.startsWith("DELETE")) return "DELETE";
        if (trimmed.startsWith("CREATE")) return "CREATE";
        if (trimmed.startsWith("MERGE")) return "MERGE";
        if (trimmed.startsWith("ALTER")) return "ALTER";
        if (trimmed.startsWith("DROP")) return "DROP";
        if (trimmed.startsWith("TRUNCATE")) return "TRUNCATE";
        return "UNKNOWN";
    }

    /**
     * 从 Sidecar JSON 字段读取字符串（null / 空串统一为空字符串）
     */
    private static String readString(Map<String, Object> map, String key) {
        return readString(map, key, "");
    }

    /**
     * 从 Sidecar JSON 字段读取字符串，缺失或 null 时返回默认值
     */
    private static String readString(Map<String, Object> map, String key, String defaultValue) {
        if (map == null) {
            return defaultValue;
        }
        Object value = map.get(key);
        if (value == null) {
            return defaultValue;
        }
        String text = value.toString();
        return text.isBlank() ? defaultValue : text;
    }
}
