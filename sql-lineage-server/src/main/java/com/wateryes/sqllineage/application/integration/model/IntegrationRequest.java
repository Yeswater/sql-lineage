package com.wateryes.sqllineage.application.integration.model;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.util.Map;

/**
 * 集成分析请求参数
 * <p>
 * 支持 Excel 导入（sheetName/sheetIndex）和 JSON 导入（jsonPath）两种模式。
 *
 * @author wateryes
 */
@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class IntegrationRequest {

    /** Excel 模式：Sheet 名称 */
    private String sheetName;

    /** Excel 模式：Sheet 索引（从 0 开始） */
    private Integer sheetIndex;

    /** JSON 模式：用户选择的数据路径（如 "$.data.items"） */
    private String jsonPath;

    /** JSON 模式：SQL 文本字段名，指定提取哪个字段的完整 SQL（不为空时启用 SQL 提取模式） */
    private String sqlTextField;

    /** 列名映射：源列名 → 目标列名 */
    private Map<String, String> columnMapping;

    /** 目标表名 */
    private String tableName;

    /** 纯 SQL 文本 */
    private String sqlText;

    /** 是否直接 SQL 分析 */
    private boolean directSql;
}
