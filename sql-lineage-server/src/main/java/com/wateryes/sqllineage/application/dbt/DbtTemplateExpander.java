package com.wateryes.sqllineage.application.dbt;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Component;

import java.util.*;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/**
 * dbt/Jinja 模板展开器
 * <p>
 * 展开 dbt 项目中的 Jinja 模板语法（{{ ref() }}、{{ source() }}、{{ config() }} 等），
 * 将模板 SQL 转换为标准 SQL 供传统解析器进行血缘分析。
 * </p>
 *
 * <h3>支持展开的语法：</h3>
 * <ul>
 *   <li>{@code {{ ref('model_name') }} → 模型引用，替换为实际表名</li>
 *   <li>{@code {{ source('source_name', 'table_name') }} → 源引用，替换为 source_name.table_name</li>
 *   <li>{@code {{ config(...) }} → 配置块，直接移除</li>
 *   <li>{@code {% ... %} → Jinja 控制块（for/if/set 等），直接移除</li>
 *   <li>{@code {# ... #} → Jinja 注释，直接移除</li>
 * </ul>
 *
 * @author wateryes
 */
@Component
public class DbtTemplateExpander {

    private static final Logger log = LoggerFactory.getLogger(DbtTemplateExpander.class);

    /** 匹配 {{ ref('model_name') }} 或 {{ ref("model_name") }} */
    private static final Pattern REF_PATTERN = Pattern.compile(
            "\\{\\{\\s*ref\\s*\\(\\s*['\"]([^'\"]+)['\"]\\s*\\)\\s*}}",
            Pattern.CASE_INSENSITIVE
    );

    /** 匹配 {{ source('source_name', 'table_name') }} */
    private static final Pattern SOURCE_PATTERN = Pattern.compile(
            "\\{\\{\\s*source\\s*\\(\\s*['\"]([^'\"]+)['\"]\\s*,\\s*['\"]([^'\"]+)['\"]\\s*\\)\\s*}}",
            Pattern.CASE_INSENSITIVE
    );

    /** 匹配 {{ config(...) }} 块 */
    private static final Pattern CONFIG_PATTERN = Pattern.compile(
            "\\{\\{\\s*config\\s*\\([^)]*\\)\\s*}}",
            Pattern.CASE_INSENSITIVE
    );

    /** 匹配 {% ... %} Jinja 控制块（多行） */
    private static final Pattern JINJA_BLOCK_PATTERN = Pattern.compile(
            "\\{%[-+]?[^%]+%}",
            Pattern.CASE_INSENSITIVE
    );

    /** 匹配 {# ... #} Jinja 注释 */
    private static final Pattern JINJA_COMMENT_PATTERN = Pattern.compile(
            "\\{#[-]?[^#]*#}"
    );

    /** dbt 模型名称 → 实际表名的映射（由调用方设置） */
    private Map<String, String> modelTableMapping = new LinkedHashMap<>();

    /**
     * 设置模型名称到实际表名的映射
     *
     * @param mapping 模型名 → 表名映射
     */
    public void setModelTableMapping(Map<String, String> mapping) {
        this.modelTableMapping = new LinkedHashMap<>(mapping);
    }

    /**
     * 展开 dbt 模板 SQL
     *
     * @param templateSql 包含 Jinja 模板语法的 SQL
     * @return 展开后的标准 SQL
     */
    public String expand(String templateSql) {
        if (templateSql == null || templateSql.isBlank()) {
            return templateSql;
        }

        String result = templateSql;

        // 1. 移除 Jinja 注释 {# ... #}
        result = JINJA_COMMENT_PATTERN.matcher(result).replaceAll("");

        // 2. 移除 config 块 {{ config(...) }}
        result = CONFIG_PATTERN.matcher(result).replaceAll("");

        // 3. 展开 {{ source('name', 'table') }} → name.table
        result = expandSources(result);

        // 4. 展开 {{ ref('model_name') }} → 映射后的表名
        result = expandRefs(result);

        // 5. 移除剩余的 {% ... %} 控制块
        result = JINJA_BLOCK_PATTERN.matcher(result).replaceAll("");

        // 6. 清理多余的空白行
        result = result.replaceAll("\\n\\s*\\n", "\n").trim();

        log.debug("dbt 模板展开完成: 原始长度={}, 展开后长度={}", templateSql.length(), result.length());
        return result;
    }

    /**
     * 展开 {{ source() }} 引用
     */
    private String expandSources(String sql) {
        StringBuffer sb = new StringBuffer();
        Matcher matcher = SOURCE_PATTERN.matcher(sql);
        while (matcher.find()) {
            String sourceName = matcher.group(1);
            String tableName = matcher.group(2);
            String replacement = sourceName + "." + tableName;
            matcher.appendReplacement(sb, Matcher.quoteReplacement(replacement));
        }
        matcher.appendTail(sb);
        return sb.toString();
    }

    /**
     * 展开 {{ ref() }} 引用
     */
    private String expandRefs(String sql) {
        StringBuffer sb = new StringBuffer();
        Matcher matcher = REF_PATTERN.matcher(sql);
        while (matcher.find()) {
            String modelName = matcher.group(1);
            String replacement = modelTableMapping.getOrDefault(modelName, modelName);
            matcher.appendReplacement(sb, Matcher.quoteReplacement(replacement));
        }
        matcher.appendTail(sb);
        return sb.toString();
    }

    /**
     * 检测 SQL 是否包含 dbt 模板语法
     *
     * @param sql SQL 文本
     * @return true 如果包含 dbt 模板语法
     */
    public boolean containsDbtSyntax(String sql) {
        if (sql == null || sql.isBlank()) {
            return false;
        }
        return REF_PATTERN.matcher(sql).find()
                || SOURCE_PATTERN.matcher(sql).find()
                || JINJA_BLOCK_PATTERN.matcher(sql).find()
                || JINJA_COMMENT_PATTERN.matcher(sql).find();
    }

    /**
     * 从 dbt 模板中提取所有引用的模型名称
     *
     * @param sql dbt 模板 SQL
     * @return 引用的模型名称列表
     */
    public List<String> extractReferencedModels(String sql) {
        if (sql == null || sql.isBlank()) {
            return List.of();
        }

        Set<String> models = new LinkedHashSet<>();

        // 提取 ref() 中的模型名
        Matcher refMatcher = REF_PATTERN.matcher(sql);
        while (refMatcher.find()) {
            models.add(refMatcher.group(1));
        }

        return List.copyOf(models);
    }
}
