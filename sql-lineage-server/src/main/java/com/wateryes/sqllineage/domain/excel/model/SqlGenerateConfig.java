package com.wateryes.sqllineage.domain.excel.model;

import lombok.Builder;
import lombok.Data;

/**
 * SQL 生成配置
 *
 * @author wateryes
 */
@Data
@Builder
public class SqlGenerateConfig {

    /** 目标表名 */
    private String tableName;

    /** 是否忽略空值 */
    @Builder.Default
    private boolean ignoreNull = false;

    /** 日期格式 */
    @Builder.Default
    private String dateFormat = "yyyy-MM-dd";

    /** 批量 INSERT 前缀模板，默认：INSERT INTO {tableName} ( */
    private String batchInsertPrefix;

    /** 批量 INSERT 后缀模板，默认：) VALUES  */
    private String batchInsertSuffix;

    /** 批量 INSERT 每批行数，默认 1000 */
    @Builder.Default
    private int batchSize = 1000;

    /** 是否启用批量 INSERT 模式（INSERT INTO t (cols) VALUES (v1), (v2)...） */
    @Builder.Default
    private boolean batchMode = true;

    public String getBatchInsertPrefix() {
        return batchInsertPrefix != null ? batchInsertPrefix : "INSERT INTO " + tableName + " (";
    }

    public String getBatchInsertSuffix() {
        return batchInsertSuffix != null ? batchInsertSuffix : ") VALUES ";
    }
}
