package com.wateryes.easyexcel.model;

import lombok.Builder;
import lombok.Data;

@Data
@Builder
public class SqlGenerateConfig {

    private String tableName;

    private boolean ignoreNull;

    @Builder.Default
    private String dateFormat = "yyyy-MM-dd";

    private String batchInsertPrefix;

    private String batchInsertSuffix;

    public String getBatchInsertPrefix() {
        return batchInsertPrefix != null ? batchInsertPrefix : "INSERT INTO " + tableName + " (";
    }

    public String getBatchInsertSuffix() {
        return batchInsertSuffix != null ? batchInsertSuffix : ") VALUES ";
    }
}
