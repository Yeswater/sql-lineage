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

    /**
     * 表节点信息
     */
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
