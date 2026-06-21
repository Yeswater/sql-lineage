package com.wateryes.sqllineage.interfaces.rest.dto;

import com.wateryes.sqllineage.domain.ai.model.KnowledgeScopeEnum;
import jakarta.validation.constraints.NotBlank;
import lombok.Data;

import java.time.LocalDateTime;

/**
 * 知识片段 VO
 */
@Data
public class KnowledgeChunkVO {

    /** 主键 ID */
    private Long id;

    /** 标题 */
    private String title;

    /** 正文 */
    private String content;

    /** 标签 */
    private String tags;

    /** 生效范围 */
    private KnowledgeScopeEnum scope;

    /** 创建时间 */
    private LocalDateTime createdAt;

    /** 更新时间 */
    private LocalDateTime updatedAt;
}
