package com.wateryes.sqllineage.interfaces.rest.dto;

import com.wateryes.sqllineage.domain.ai.model.AuditCopilotSuggestionEnum;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.util.List;

/**
 * 审核 Copilot 响应 VO
 */
@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class AuditCopilotVO {

    /** 冲突摘要 */
    private String conflictSummary;

    /** 建议结论 */
    private AuditCopilotSuggestionEnum suggestion;

    /** 理由列表 */
    private List<String> reasons;

    /** 引用字段说明（confidence、conflict_type 等） */
    private List<String> citations;
}
