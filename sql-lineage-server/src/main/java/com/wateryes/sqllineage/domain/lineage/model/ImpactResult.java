package com.wateryes.sqllineage.domain.lineage.model;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.util.List;

/**
 * 影响分析结果——查询某张表变更时，会影响到哪些下游表
 *
 * @author wateryes
 */
@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class ImpactResult {

    /** 被分析的表名 */
    private String tableName;

    /** 直接下游表列表（depth=1） */
    private List<DownstreamTable> directDownstream;

    /** 间接下游表列表（depth>1） */
    private List<DownstreamTable> indirectDownstream;

    /** 总共影响的表数 */
    private Integer totalAffectedN;

    /** 影响路径列表 */
    private List<ImpactPath> paths;

    /**
     * 下游表信息
     */
    @Data
    @Builder
    @NoArgsConstructor
    @AllArgsConstructor
    public static class DownstreamTable {

        /** 表名 */
        private String tableName;

        /** 关系类型 */
        private String relationType;

        /** 距离起始表的深度 */
        private Integer depth;
    }

    /**
     * 影响路径
     */
    @Data
    @Builder
    @NoArgsConstructor
    @AllArgsConstructor
    public static class ImpactPath {

        /** 路径上的表名序列 */
        private List<String> path;

        /** 路径涉及的 SQL 来源 */
        private List<String> sqlSources;
    }
}
