package com.wateryes.sqllineage.interfaces.rest.iam.dto;

import lombok.Builder;
import lombok.Data;

/**
 * 路由元信息
 */
@Data
@Builder
public class MenuMetaDTO {

    /** 标题 */
    private String title;

    /** 图标 */
    private String icon;

    /** 是否缓存 */
    private Boolean noCache;

    /** 外链地址 */
    private String link;
}
