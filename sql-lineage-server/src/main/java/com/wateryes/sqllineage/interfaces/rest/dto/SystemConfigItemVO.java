package com.wateryes.sqllineage.interfaces.rest.dto;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

/**
 * 系统配置项 VO（含说明，供设置页展示）
 */
@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class SystemConfigItemVO {

    /** 配置键 */
    private String configKey;

    /** 配置值 */
    private String configValue;

    /** 值类型：STRING / BOOLEAN / ENUM */
    private String valueType;

    /** 展示名称 */
    private String label;

    /** 详细说明 */
    private String description;

    /** 分类：parser / ai / appearance */
    private String category;
}
