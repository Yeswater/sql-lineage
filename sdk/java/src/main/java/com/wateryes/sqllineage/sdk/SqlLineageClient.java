package com.wateryes.sqllineage.sdk;

import com.fasterxml.jackson.core.type.TypeReference;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.fasterxml.jackson.datatype.jsr310.JavaTimeModule;

import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.time.Duration;
import java.util.List;
import java.util.Map;

/**
 * SQL 血缘分析平台 Java SDK 客户端
 * <p>
 * 提供便捷的 API 调用方式，封装 HTTP 请求和响应解析。
 * 使用 Java 21 原生 HttpClient，无外部依赖冲突。
 * </p>
 *
 * <h3>使用示例</h3>
 * <pre>{@code
 * SqlLineageClient client = new SqlLineageClient("http://localhost:8080");
 *
 * // 分析 SQL 血缘
 * SqlLineageResult result = client.analyzeSql("SELECT a, b FROM t1");
 *
 * // 影响分析
 * ImpactResult impact = client.analyzeImpact("dwd.fact_order", 10);
 *
 * // 获取工作台统计
 * DashboardStats stats = client.getDashboardStats();
 * }</pre>
 *
 * @author wateryes
 */
public class SqlLineageClient {

    private final String baseUrl;
    private final String apiKey;
    private final HttpClient httpClient;
    private final ObjectMapper objectMapper;

    /** 默认请求超时（秒） */
    private static final int DEFAULT_TIMEOUT_SECONDS = 30;

    /**
     * 创建客户端
     *
     * @param baseUrl 服务基础 URL（如 "http://localhost:8080"）
     */
    public SqlLineageClient(String baseUrl) {
        this(baseUrl, null, DEFAULT_TIMEOUT_SECONDS);
    }

    /**
     * 创建客户端（自定义超时，无 API Key）
     */
    public SqlLineageClient(String baseUrl, int timeoutSeconds) {
        this(baseUrl, null, timeoutSeconds);
    }

    /**
     * 创建客户端（带 API Key，用于 /api/v1/sqllineage 接口鉴权）
     */
    public SqlLineageClient(String baseUrl, String apiKey) {
        this(baseUrl, apiKey, DEFAULT_TIMEOUT_SECONDS);
    }

    /**
     * 创建客户端（API Key + 超时）
     */
    public SqlLineageClient(String baseUrl, String apiKey, int timeoutSeconds) {
        this.baseUrl = baseUrl.endsWith("/") ? baseUrl.substring(0, baseUrl.length() - 1) : baseUrl;
        this.apiKey = apiKey;
        this.httpClient = HttpClient.newBuilder()
                .connectTimeout(Duration.ofSeconds(timeoutSeconds))
                .build();
        this.objectMapper = new ObjectMapper();
        this.objectMapper.registerModule(new JavaTimeModule());
    }

    // ========== 血缘分析 ==========

    /**
     * 分析 SQL 血缘（文本方式）
     */
    public SqlLineageResult analyzeSql(String sqlText) throws Exception {
        String json = post("/api/v1/sqllineage/analyze/sql", sqlText, "text/plain");
        return extractData(json, SqlLineageResult.class);
    }

    /**
     * 分析 SQL 血缘（请求体方式）
     */
    public SqlLineageResult analyzeSql(String sqlText, String dialect, boolean enableAi) throws Exception {
        Map<String, Object> body = Map.of(
                "sqlText", sqlText,
                "dialect", dialect,
                "enableAiEnhance", enableAi
        );
        String json = post("/api/v1/sqllineage/analyze", body);
        return extractData(json, SqlLineageResult.class);
    }

    // ========== 影响分析 ==========

    /**
     * 执行影响分析
     */
    public ImpactResult analyzeImpact(String tableName, int depth) throws Exception {
        String json = get("/api/v1/impact/analyze", Map.of("tableName", tableName, "depth", String.valueOf(depth)));
        return extractData(json, ImpactResult.class);
    }

    // ========== 溯源分析 ==========

    /**
     * 执行溯源分析
     */
    public TraceResult analyzeTrace(String tableName, int depth) throws Exception {
        String json = get("/api/v1/trace/analyze", Map.of("tableName", tableName, "depth", String.valueOf(depth)));
        return extractData(json, TraceResult.class);
    }

    // ========== 存储过程分析 ==========

    /**
     * 分析存储过程血缘
     */
    public ProcedureResult analyzeProcedure(String procedureText) throws Exception {
        String json = post("/api/v1/sqllineage/analyze/procedure", procedureText, "text/plain");
        return extractData(json, ProcedureResult.class);
    }

    // ========== dbt 分析 ==========

    /**
     * 分析 dbt 模型血缘
     */
    public SqlLineageResult analyzeDbtModel(String modelName, String templateSql,
                                             Map<String, String> modelMapping) throws Exception {
        Map<String, Object> body = Map.of(
                "modelName", modelName,
                "templateSql", templateSql,
                "modelMapping", modelMapping
        );
        String json = post("/api/v1/dbt/analyze", body);
        return extractData(json, SqlLineageResult.class);
    }

    // ========== 仪表盘 ==========

    /**
     * 获取工作台统计数据
     */
    public DashboardStats getDashboardStats() throws Exception {
        String json = get("/api/v1/sqllineage/dashboard/stats", Map.of());
        return extractData(json, DashboardStats.class);
    }

    // ========== HTTP 工具方法 ==========

    private String get(String path, Map<String, String> params) throws Exception {
        StringBuilder url = new StringBuilder(baseUrl).append(path);
        if (!params.isEmpty()) {
            url.append("?");
            params.forEach((k, v) -> url.append(k).append("=").append(v).append("&"));
            url.setLength(url.length() - 1);
        }

        HttpRequest.Builder builder = HttpRequest.newBuilder()
                .uri(URI.create(url.toString()))
                .header("Accept", "application/json");
        applyApiKey(builder);
        HttpRequest request = builder.GET().build();

        HttpResponse<String> response = httpClient.send(request, HttpResponse.BodyHandlers.ofString());
        return response.body();
    }

    private String post(String path, Object body) throws Exception {
        return post(path, body, "application/json");
    }

    private String post(String path, Object body, String contentType) throws Exception {
        String jsonBody = body instanceof String s ? s : objectMapper.writeValueAsString(body);

        HttpRequest.Builder builder = HttpRequest.newBuilder()
                .uri(URI.create(baseUrl + path))
                .header("Content-Type", contentType)
                .header("Accept", "application/json");
        applyApiKey(builder);
        HttpRequest request = builder
                .POST(HttpRequest.BodyPublishers.ofString(jsonBody))
                .build();

        HttpResponse<String> response = httpClient.send(request, HttpResponse.BodyHandlers.ofString());
        return response.body();
    }

    private void applyApiKey(HttpRequest.Builder builder) {
        if (apiKey != null && !apiKey.isBlank()) {
            builder.header("X-Api-Key", apiKey);
        }
    }

    @SuppressWarnings("unchecked")
    private <T> T extractData(String json, Class<T> clazz) throws Exception {
        Map<String, Object> result = objectMapper.readValue(json, new TypeReference<>() {});
        Object data = result.get("data");
        if (data == null) {
            return null;
        }
        return objectMapper.convertValue(data, clazz);
    }

    // ========== 数据模型 ==========

    public record SqlLineageResult(String summary, List<Map<String, Object>> sourceTables,
                                    List<Map<String, Object>> targetTables, List<Map<String, Object>> relations) {}

    public record ImpactResult(Map<String, Object> table, List<Map<String, Object>> directDownstream,
                                int totalAffectedN) {}

    public record TraceResult(Map<String, Object> table, List<Map<String, Object>> directUpstream,
                               int totalAffectedN) {}

    public record ProcedureResult(List<Map<String, Object>> innerSqls,
                                   List<String> mergedSourceTables, List<String> mergedTargetTables) {}

    public record DashboardStats(long totalAnalyses, long todayAnalyses, long tableCount, long errorCount) {}
}
