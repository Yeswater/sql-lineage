package com.wateryes.sqllineage.interfaces.rest.dto;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.util.List;
import java.util.Map;

/**
 * Agent 工具 Manifest VO
 */
@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class ToolManifestVO {

    /** 工具列表 */
    private List<ToolDefinitionVO> tools;

    /**
     * 单个工具定义
     */
    @Data
    @Builder
    @NoArgsConstructor
    @AllArgsConstructor
    public static class ToolDefinitionVO {

        /** 工具名 */
        private String name;

        /** 描述 */
        private String description;

        /** JSON Schema 风格参数 */
        private Map<String, Object> parameters;
    }
}
