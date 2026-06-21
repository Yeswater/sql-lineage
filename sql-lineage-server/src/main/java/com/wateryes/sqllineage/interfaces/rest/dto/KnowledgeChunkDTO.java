package com.wateryes.sqllineage.interfaces.rest.dto;

import jakarta.validation.constraints.NotBlank;
import lombok.Data;

/**
 * 知识片段创建/更新 DTO
 */
@Data
public class KnowledgeChunkDTO {

    /** 标题 */
    @NotBlank(message = "标题不能为空")
    private String title;

    /** 正文 */
    @NotBlank(message = "正文不能为空")
    private String content;

    /** 标签 */
    private String tags;

    /** 生效范围 */
    private String scope;
}
