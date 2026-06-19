package com.wateryes.sqllineage.domain.lineage.model;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.util.List;

/**
 * 溯源分析结果——查询某张表的数据来源于哪些上游表
 *
 * @author wateryes
 */
@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class TraceResult {

    /** 被分析的表名 */
    private String tableName;

    /** 直接上游表列表（depth=1） */
    private List<UpstreamTable> directUpstream;

    /** 间接上游表列表（depth>1） */
    private List<UpstreamTable> indirectUpstream;

    /** 总共涉及的上游表数 */
    private Integer totalAffectedN;

    /** 溯源路径列表 */
    private List<TracePath> paths;

    /**
     * 上游表信息
     */
    @Data
    @Builder
    @NoArgsConstructor
    @AllArgsConstructor
    public static class UpstreamTable {

        /** 表名 */
        private String tableName;

        /** 关系类型 */
        private String relationType;

        /** 距离起始表的深度 */
        private Integer depth;
    }

    /**
     * 溯源路径
     */
    @Data
    @Builder
    @NoArgsConstructor
    @AllArgsConstructor
    public static class TracePath {

        /** 路径上的表名序列 */
        private List<String> path;

        /** 路径涉及的 SQL 来源 */
        private List<String> sqlSources;
    }
}
