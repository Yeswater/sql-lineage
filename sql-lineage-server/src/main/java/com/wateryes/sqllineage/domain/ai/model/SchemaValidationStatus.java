package com.wateryes.sqllineage.domain.ai.model;

/**
 * Schema 推断列校验状态
 */
public enum SchemaValidationStatus {

    /** 与元数据、Parser 一致 */
    OK,

    /** 类型与元数据不一致等警告 */
    WARN,

    /** 列名与 Parser/元数据严重冲突 */
    CONFLICT
}
