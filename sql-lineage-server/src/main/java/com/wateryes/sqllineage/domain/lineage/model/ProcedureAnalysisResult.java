package com.wateryes.sqllineage.domain.lineage.model;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.util.List;

/**
 * 存储过程血缘分析结果
 *
 * @author wateryes
 */
@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class ProcedureAnalysisResult {

    /** 内部 SQL 列表 */
    private List<InnerSqlResult> innerSqls;

    /** 合并后的源表名列表（去重） */
    private List<String> mergedSourceTables;

    /** 合并后的目标表名列表（去重） */
    private List<String> mergedTargetTables;

    /** 合并后的血缘关系列表 */
    private List<LineageRelation> mergedRelations;
}
