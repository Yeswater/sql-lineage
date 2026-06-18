package com.wateryes.sqllineage.domain.lineage.model;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.util.List;

/**
 * 融合引擎输出结果
 * <p>
 * 由 LineageFusionEngine 融合传统解析器与 AI 分析结果后产出，
 * 包含表级/字段级血缘、置信度、冲突列表等信息。
 */
@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class FusionResult {

    /** 源表列表（表级融合结果） */
    private List<LineageTableNode> sourceTables;

    /** 目标表列表（表级融合结果） */
    private List<LineageTableNode> targetTables;

    /** 字段级血缘关系（合并后的） */
    private List<LineageRelation> relations;

    /** 总体置信度 */
    private ConfidenceLevel confidence;

    /** 冲突描述列表 */
    private List<String> conflicts;

    /** 解析来源：parser / ai / hybrid */
    private String parseSource;
}
