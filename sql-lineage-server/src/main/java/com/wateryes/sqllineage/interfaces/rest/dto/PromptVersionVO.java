package com.wateryes.sqllineage.interfaces.rest.dto;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.util.List;

/**
 * Prompt 版本只读信息 VO
 */
@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class PromptVersionVO {

    /** Prompt 键 */
    private String promptKey;

    /** 展示名称 */
    private String label;

    /** 当前版本号 */
    private String version;

    /** 内容预览（前 120 字符） */
    private String contentPreview;

    /**
     * Prompt 版本列表响应
     */
    @Data
    @Builder
    @NoArgsConstructor
    @AllArgsConstructor
    public static class ListResponse {
        private List<PromptVersionVO> prompts;
    }
}
