package com.wateryes.sqllineage.interfaces.rest.dto;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.util.List;

/**
 * 血缘浏览视图对象
 * <p>
 * 统一返回上下游血缘关系，合并影响分析（下游）和溯源分析（上游）的结果。
 *
 * @author wateryes
 */
@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class LineageBrowseVO {

    /** 上游表列表 */
    private List<TableNode> upstream;

    /** 下游表列表 */
    private List<TableNode> downstream;

    /** 上游摘要信息 */
    private String upstreamSummary;

    /** 下游摘要信息 */
    private String downstreamSummary;

    /** 列级直接关系（指定 columnName 时填充） */
    private List<ColumnRelationNode> columnRelations;

    /** 表级血缘边（browse 子图内 dedupe，供 G6 拓扑渲染） */
    private List<TableEdge> tableEdges;

    /**
     * 表级边
     */
    @Data
    @Builder
    @NoArgsConstructor
    @AllArgsConstructor
    public static class TableEdge {

        /** 源表 */
        private String sourceTable;

        /** 目标表 */
        private String targetTable;

        /** 关系类型 */
        private String relationType;

        /** 置信度（ConfidenceLevel 枚举名） */
        private String confidence;

        /** 解析来源：parser / ai / hybrid */
        private String parseSource;
    }

    /**
     * 列级关系节点
     */
    @Data
    @Builder
    @NoArgsConstructor
    @AllArgsConstructor
    public static class ColumnRelationNode {

        /** 源表 */
        private String sourceTable;

        /** 源列 */
        private String sourceColumn;

        /** 目标表 */
        private String targetTable;

        /** 目标列 */
        private String targetColumn;

        /** 关系类型 */
        private String relationType;

        /** 置信度（ConfidenceLevel 枚举名） */
        private String confidence;

        /** 解析来源：parser / ai / hybrid */
        private String parseSource;
    }
    @Data
    @Builder
    @NoArgsConstructor
    @AllArgsConstructor
    public static class TableNode {

        /** 表名 */
        private String tableName;

        /** 关系类型 */
        private String relationType;

        /** 距离当前表的深度 */
        private Integer depth;
    }
}
