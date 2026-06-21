package com.wateryes.sqllineage.interfaces.rest.dto;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.time.LocalDateTime;
import java.util.List;

/**
 * Prompt 评测用例 VO
 */
@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class PromptEvalCaseVO {

    /** 用例 ID */
    private Long id;

    /** Prompt 配置键 */
    private String promptKey;

    /** 用例名称 */
    private String caseName;

    /** 输入文本 */
    private String inputText;

    /** 期望关键词（逗号分隔） */
    private String expectKeywords;

    /** 是否内置 */
    private Boolean builtin;

    /** 创建时间 */
    private LocalDateTime createdAt;
}
