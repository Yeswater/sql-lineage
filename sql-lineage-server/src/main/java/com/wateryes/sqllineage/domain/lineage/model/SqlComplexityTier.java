package com.wateryes.sqllineage.domain.lineage.model;

/**
 * SQL 复杂度分级（规则分类，非 ML）
 */
public enum SqlComplexityTier {

    /** 简单 SQL：可走 PARSER_ONLY 降本 */
    SIMPLE,

    /** 复杂 SQL：建议 HYBRID */
    COMPLEX
}
