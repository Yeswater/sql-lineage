package com.wateryes.sqllineage.model;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class LineageRelation {

    private String sourceTable;

    private String sourceColumn;

    private String targetTable;

    private String targetColumn;

    private String relationType;
}
