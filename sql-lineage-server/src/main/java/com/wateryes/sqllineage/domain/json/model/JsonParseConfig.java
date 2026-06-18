package com.wateryes.sqllineage.domain.json.model;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.util.Map;

/**
 * JSON 解析配置
 * <p>
 * 与 {@link com.wateryes.sqllineage.domain.excel.model.ExcelParseConfig} 对应，
 * 提供两种解析模式：
 * <ul>
 *   <li><b>SQL 提取模式</b>（sqlTextField 不为空）：提取指定字段的完整 SQL 文本，直接用于血缘分析</li>
 *   <li><b>数据转 SQL 模式</b>（sqlTextField 为空）：将 JSON 数据行转为 INSERT SQL（默认行为）</li>
 * </ul>
 *
 * @author wateryes
 */
@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class JsonParseConfig {

    /** JSON Path 表达式，指定要解析的数组路径（如 "$.data.items"） */
    private String jsonPath;

    /** SQL 文本字段名：当设置此字段时，改为提取该字段的完整 SQL 文本而非生成 INSERT SQL */
    private String sqlTextField;

    /** 字段映射：JSON 字段名 → SQL 列名（仅数据转 SQL 模式生效） */
    private Map<String, String> columnMapping;

    /** 批量处理大小（默认 1000） */
    @Builder.Default
    private int batchSize = 1000;

    /**
     * 判断是否为 SQL 提取模式
     */
    public boolean isExtractMode() {
        return sqlTextField != null && !sqlTextField.isBlank();
    }
}
