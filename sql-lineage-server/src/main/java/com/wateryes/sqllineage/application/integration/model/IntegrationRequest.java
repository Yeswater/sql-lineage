package com.wateryes.sqllineage.application.integration.model;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.util.Map;

@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class IntegrationRequest {

    private String sheetName;

    private Integer sheetIndex;

    private Map<String, String> columnMapping;

    private String tableName;

    private String sqlText;

    private boolean directSql;
}
