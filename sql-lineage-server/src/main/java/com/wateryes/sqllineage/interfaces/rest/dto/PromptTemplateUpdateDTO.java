package com.wateryes.sqllineage.interfaces.rest.dto;

import jakarta.validation.constraints.NotBlank;
import lombok.Data;

/**
 * Prompt 模板更新请求 DTO
 */
@Data
public class PromptTemplateUpdateDTO {

    /** Prompt 正文 */
    @NotBlank(message = "content 不能为空")
    private String content;

    /** 版本号（可选，默认递增或保持） */
    private String version;

    /** 状态：ACTIVE / INACTIVE（可选） */
    private String status;
}
