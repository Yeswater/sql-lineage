package com.wateryes.sqllineage.interfaces.rest.dto;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.time.LocalDateTime;
import java.util.List;

/**
 * Prompt 模板详情 VO
 */
@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class PromptTemplateVO {

    /** Prompt 配置键 */
    private String promptKey;

    /** 展示标签（枚举名） */
    private String label;

    /** Prompt 正文 */
    private String content;

    /** 版本号 */
    private String version;

    /** 状态：ACTIVE / INACTIVE */
    private String status;

    /** 最后更新人 */
    private String updatedBy;

    /** 最后更新时间 */
    private LocalDateTime updatedAt;

    /**
     * Prompt 模板列表响应
     */
    @Data
    @Builder
    @NoArgsConstructor
    @AllArgsConstructor
    public static class ListResponse {
        /** 模板列表 */
        private List<PromptTemplateVO> templates;
    }
}
