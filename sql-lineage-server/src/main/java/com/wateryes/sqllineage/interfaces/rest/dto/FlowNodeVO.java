package com.wateryes.sqllineage.interfaces.rest.dto;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.time.LocalDateTime;

/**
 * 流程节点 VO
 *
 * @author wateryes
 */
@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class FlowNodeVO {

    /** 节点 ID */
    private Long id;

    /** 任务 ID */
    private String taskId;

    /** 分析记录 ID */
    private Long analysisId;

    /** 节点名称 */
    private String nodeName;

    /** 节点状态 */
    private String nodeStatus;

    /** 节点顺序 */
    private Integer nodeOrder;

    /** 输入数据 */
    private String inputData;

    /** 输出数据 */
    private String outputData;

    /** 错误信息 */
    private String errorMessage;

    /** 开始时间 */
    private LocalDateTime startedAt;

    /** 完成时间 */
    private LocalDateTime completedAt;

    /** 耗时（毫秒） */
    private Long durationMs;

    /** 创建时间 */
    private LocalDateTime createdAt;
}
