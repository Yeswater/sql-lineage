package com.wateryes.sqllineage.interfaces.rest.dto;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.util.List;

/**
 * 全局表级血缘图谱视图对象
 * <p>
 * 供血缘浏览页力导向全局图谱渲染，边结构复用 {@link LineageBrowseVO.TableEdge}。
 */
@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class GlobalLineageGraphVO {

    /** 图谱节点（表） */
    private List<GraphNode> nodes;

    /** 表级边 */
    private List<LineageBrowseVO.TableEdge> edges;

    /** 摘要说明 */
    private String summary;

    /**
     * 图谱表节点
     */
    @Data
    @Builder
    @NoArgsConstructor
    @AllArgsConstructor
    public static class GraphNode {

        /** 表名（含 schema 前缀时保留完整名） */
        private String tableName;

        /** 关联边数量（度数，供前端可选展示） */
        private Integer degree;
    }
}
