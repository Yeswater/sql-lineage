package com.wateryes.sqllineage.interfaces.rest.dto;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.util.List;

/**
 * 实时血缘数据流图 VO——聚合最近 N 条实时事件的表节点与字段关系
 */
@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class RealtimeFlowGraphVO {

    /** 参与聚合的实时事件数（含无 analysisId 的条目） */
    private int eventCount;

    /** 用于构图的分析记录数 */
    private int analysisCount;

    /** 合并后的表节点 */
    private List<RealtimeGraphNodeVO> nodes;

    /** 合并后的字段关系 */
    private List<RealtimeGraphRelationVO> relations;
}
