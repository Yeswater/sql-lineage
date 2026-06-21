package com.wateryes.sqllineage.interfaces.rest.dto;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.util.List;

/**
 * 双分析对比 AI 解读 VO
 */
@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class CompareInterpretVO {

    /** 总体摘要 */
    private String summary;

    /** 新增血缘边描述 */
    private List<String> added;

    /** 删除血缘边描述 */
    private List<String> removed;

    /** 风险说明 */
    private List<String> riskNotes;
}
