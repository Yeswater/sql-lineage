package com.wateryes.sqllineage.domain.lineage.model;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.util.ArrayList;
import java.util.List;

/**
 * 规则执行结果 - 表级 + 字段级血缘
 */
@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class LineageResult {

    /** 源表列表 */
    private List<LineageTableNode> sourceTables;

    /** 目标表列表 */
    private List<LineageTableNode> targetTables;

    /** 血缘关系列表 */
    private List<LineageRelation> relations;

    /**
     * 合并另一个结果
     *
     * @param other 另一个血缘结果
     */
    public void merge(LineageResult other) {
        if (other == null) {
            return;
        }
        if (other.getSourceTables() != null) {
            if (this.sourceTables == null) {
                this.sourceTables = new ArrayList<>();
            }
            this.sourceTables.addAll(other.getSourceTables());
        }
        if (other.getTargetTables() != null) {
            if (this.targetTables == null) {
                this.targetTables = new ArrayList<>();
            }
            this.targetTables.addAll(other.getTargetTables());
        }
        if (other.getRelations() != null) {
            if (this.relations == null) {
                this.relations = new ArrayList<>();
            }
            this.relations.addAll(other.getRelations());
        }
    }
}
