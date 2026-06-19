package com.wateryes.sqllineage.infrastructure.lineage;

import com.wateryes.sqllineage.application.lineage.port.ParserPort;
import com.wateryes.sqllineage.domain.lineage.model.ParsedASTNode;
import com.wateryes.sqllineage.domain.lineage.model.ParsedASTNode.SourceTable;
import com.wateryes.sqllineage.domain.lineage.model.ParsedASTNode.TargetTable;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.core.ParameterizedTypeReference;
import org.springframework.http.client.JdkClientHttpRequestFactory;
import org.springframework.stereotype.Component;
import org.springframework.web.client.RestClient;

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

    private final RestClient restClient;

    /** Sidecar 基础 URL */
    @Value("${sqlglot.sidecar.url:http://localhost:8081}")
    private String sidecarUrl;

    /** 请求超时（毫秒） */
    @Value("${sqlglot.sidecar.timeout:30000}")
    private int timeout;

    public SqlGlotSidecarClient() {
        JdkClientHttpRequestFactory factory = new JdkClientHttpRequestFactory();
        factory.setReadTimeout(java.time.Duration.ofSeconds(30));
        this.restClient = RestClient.builder()
                .requestFactory(factory)
                .build();
    }

    @Override
    public ParsedASTNode parse(String sql, String dialect) {
        long start = System.currentTimeMillis();
        try {
            // 构建请求体
            Map<String, Object> requestBody = Map.of(
                    "sql", sql,
                    "dialect", dialect != null ? normalizeDialect(dialect) : "postgres",
                    "metadata", Collections.emptyMap()
            );

            // 调用 Sidecar /parse 接口
            Map<String, Object> response = restClient.post()
                    .uri(sidecarUrl + "/parse")
                    .body(requestBody)
                    .retrieve()
                    .body(new ParameterizedTypeReference<>() {});

            long elapsed = System.currentTimeMillis() - start;
            log.info("SQLGlot Sidecar 解析完成: dialect={}, sqlLen={}, elapsed={}ms", dialect, sql.length(), elapsed);

            // 解析响应，转换为 ParsedASTNode
            return convertToParsedASTNode(response, sql);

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
                || sql.length() > 500;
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
}
