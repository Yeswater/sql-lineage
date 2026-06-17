package com.wateryes.sqllineage.domain.lineage.model;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.util.List;

@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class SqlLineageResult {

    private String originalSql;

    private String summary;

    private List<LineageTableNode> sourceTables;

    private List<LineageTableNode> targetTables;

    private List<LineageRelation> relations;

    private String rawResponse;

    /** SQL 类型：DDL / DML / DQL */
    private String sqlType;
}
