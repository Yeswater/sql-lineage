package com.wateryes.sqllineage.domain.ai.model;

/**
 * 导入预检问题级别
 */
public enum ImportPreflightIssueLevelEnum {

    /** 提示信息 */
    INFO,

    /** 警告（不阻塞） */
    WARN,

    /** 错误（strictMode 下可阻塞） */
    ERROR
}
