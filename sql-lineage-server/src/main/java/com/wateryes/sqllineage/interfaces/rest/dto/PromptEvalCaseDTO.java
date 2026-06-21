package com.wateryes.sqllineage.interfaces.rest.dto;

import jakarta.validation.constraints.NotBlank;
import lombok.Data;

/**
 * Prompt 评测用例创建/更新 DTO
 */
@Data
public class PromptEvalCaseDTO {

    /** 用例名称 */
    @NotBlank(message = "用例名称不能为空")
    private String caseName;

    /** 输入文本 */
    @NotBlank(message = "输入文本不能为空")
    private String inputText;

    /** 期望关键词（逗号分隔） */
    private String expectKeywords;
}
