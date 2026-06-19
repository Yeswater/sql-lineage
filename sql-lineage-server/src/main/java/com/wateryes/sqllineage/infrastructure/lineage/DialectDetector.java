package com.wateryes.sqllineage.infrastructure.lineage;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Component;

import java.util.LinkedHashMap;
import java.util.Map;
import java.util.regex.Pattern;

/**
 * 方言自动检测器——根据 SQL 文本特征识别数据库方言
 * <p>
 * 用于 SQLGlot 解析前自动选择合适的方言，提升解析准确率。
 * </p>
 *
 * @author wateryes
 */
@Component
public class DialectDetector {

    private static final Logger log = LoggerFactory.getLogger(DialectDetector.class);

    /** 方言特征签名表：正则表达式 -> 方言名称 */
    private static final Map<Pattern, String> DIALECT_SIGNATURES = new LinkedHashMap<>();

    static {
        // PostgreSQL 特征
        DIALECT_SIGNATURES.put(Pattern.compile("\\bARRAY_AGG\\b", Pattern.CASE_INSENSITIVE), "postgres");
        DIALECT_SIGNATURES.put(Pattern.compile("\\bSTRING_AGG\\b", Pattern.CASE_INSENSITIVE), "postgres");
        DIALECT_SIGNATURES.put(Pattern.compile("\\bDATE_TRUNC\\b", Pattern.CASE_INSENSITIVE), "postgres");
        DIALECT_SIGNATURES.put(Pattern.compile("\\bILIKE\\b", Pattern.CASE_INSENSITIVE), "postgres");
        DIALECT_SIGNATURES.put(Pattern.compile("\\bSIMILAR TO\\b", Pattern.CASE_INSENSITIVE), "postgres");

        // MySQL 特征
        DIALECT_SIGNATURES.put(Pattern.compile("\\bDATE_FORMAT\\b", Pattern.CASE_INSENSITIVE), "mysql");
        DIALECT_SIGNATURES.put(Pattern.compile("\\bUNIX_TIMESTAMP\\b", Pattern.CASE_INSENSITIVE), "mysql");
        DIALECT_SIGNATURES.put(Pattern.compile("\\bFROM_UNIXTIME\\b", Pattern.CASE_INSENSITIVE), "mysql");
        DIALECT_SIGNATURES.put(Pattern.compile("\\b`[^`]+`", Pattern.CASE_INSENSITIVE), "mysql");

        // SparkSQL 特征
        DIALECT_SIGNATURES.put(Pattern.compile("\\bCLUSTER BY\\b", Pattern.CASE_INSENSITIVE), "spark");
        DIALECT_SIGNATURES.put(Pattern.compile("\\bDISTRIBUTE BY\\b", Pattern.CASE_INSENSITIVE), "spark");
        DIALECT_SIGNATURES.put(Pattern.compile("\\bSORT BY\\b", Pattern.CASE_INSENSITIVE), "spark");

        // BigQuery 特征
        DIALECT_SIGNATURES.put(Pattern.compile("\\bGENERATE\\s+.*ARRAY\\b", Pattern.CASE_INSENSITIVE), "bigquery");
        DIALECT_SIGNATURES.put(Pattern.compile("\\bUNNEST\\b", Pattern.CASE_INSENSITIVE), "bigquery");

        // Hive 特征
        DIALECT_SIGNATURES.put(Pattern.compile("\\bLATERAL VIEW\\b", Pattern.CASE_INSENSITIVE), "hive");
        DIALECT_SIGNATURES.put(Pattern.compile("\\bPARTITIONED BY\\b", Pattern.CASE_INSENSITIVE), "hive");
        DIALECT_SIGNATURES.put(Pattern.compile("\\bROW FORMAT\\b", Pattern.CASE_INSENSITIVE), "hive");
        DIALECT_SIGNATURES.put(Pattern.compile("\\bSTORED AS\\b", Pattern.CASE_INSENSITIVE), "hive");

        // Presto/Trino 特征
        DIALECT_SIGNATURES.put(Pattern.compile("\\bJSON_EXTRACT_SCALAR\\b", Pattern.CASE_INSENSITIVE), "presto");
        DIALECT_SIGNATURES.put(Pattern.compile("\\bSPLIT_PART\\b", Pattern.CASE_INSENSITIVE), "presto");

        // Redshift 特征
        DIALECT_SIGNATURES.put(Pattern.compile("\\bLISTAGG\\b", Pattern.CASE_INSENSITIVE), "redshift");
        DIALECT_SIGNATURES.put(Pattern.compile("\\bDATE_PART\\b", Pattern.CASE_INSENSITIVE), "redshift");

        // SQL Server 特征
        DIALECT_SIGNATURES.put(Pattern.compile("\\bGETDATE\\b", Pattern.CASE_INSENSITIVE), "tsql");
        DIALECT_SIGNATURES.put(Pattern.compile("\\bTOP\\s+\\d+\\b", Pattern.CASE_INSENSITIVE), "tsql");
        DIALECT_SIGNATURES.put(Pattern.compile("\\b\\[.*?\\]", Pattern.CASE_INSENSITIVE), "tsql");
    }

    /**
     * 检测 SQL 文本所属的数据库方言
     *
     * @param sql SQL 语句
     * @return 方言名称（如 "postgres"、"mysql"、"spark"），默认返回 "postgres"
     */
    public String detect(String sql) {
        if (sql == null || sql.isBlank()) {
            return "postgres";
        }

        Map<String, Integer> scores = new LinkedHashMap<>();
        for (Map.Entry<Pattern, String> entry : DIALECT_SIGNATURES.entrySet()) {
            if (entry.getKey().matcher(sql).find()) {
                scores.merge(entry.getValue(), 1, Integer::sum);
            }
        }

        if (scores.isEmpty()) {
            return "postgres";
        }

        // 返回得分最高的方言
        String detected = scores.entrySet().stream()
                .max(Map.Entry.comparingByValue())
                .map(Map.Entry::getKey)
                .orElse("postgres");

        log.debug("方言检测结果: sqlPreview={}, detected={}, scores={}",
                sql.substring(0, Math.min(50, sql.length())), detected, scores);
        return detected;
    }

    /**
     * 判断是否需要切换解析器（非 PostgreSQL 方言优先使用 SQLGlot）
     */
    public boolean preferSqlGlot(String sql) {
        String dialect = detect(sql);
        return !"postgres".equals(dialect);
    }
}
