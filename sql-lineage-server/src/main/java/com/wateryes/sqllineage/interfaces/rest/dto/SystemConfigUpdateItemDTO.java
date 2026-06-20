package com.wateryes.sqllineage.interfaces.rest.dto;

import lombok.Data;

/**
 * 系统配置批量更新项
 */
@Data
public class SystemConfigUpdateItemDTO {

    /** 配置键 */
    private String configKey;

    /** 配置值 */
    private String configValue;
}
