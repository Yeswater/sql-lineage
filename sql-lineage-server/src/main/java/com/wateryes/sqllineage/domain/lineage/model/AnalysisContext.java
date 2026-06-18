package com.wateryes.sqllineage.domain.lineage.model;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.util.List;
import java.util.Map;

/**
 * 分析上下文 - 传递给规则引擎的上下文信息
 */
@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class AnalysisContext {

    /** 方言 */
    private String dialect;

    /** Schema 元数据（表名 → 列列表） */
    private Map<String, List<ColumnInfo>> schemaMap;

    /** 是否启用 AI 增强 */
    private boolean aiEnabled;
}
