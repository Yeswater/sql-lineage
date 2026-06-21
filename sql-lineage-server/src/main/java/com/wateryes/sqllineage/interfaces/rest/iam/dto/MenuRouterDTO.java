package com.wateryes.sqllineage.interfaces.rest.iam.dto;

import lombok.Builder;
import lombok.Data;

import java.util.List;

/**
 * 前端路由菜单节点
 */
@Data
@Builder
public class MenuRouterDTO {

    /** 菜单 ID */
    private Long id;

    /** 父菜单 ID */
    private Long parentId;

    /** 路由名称 */
    private String name;

    /** 路由路径 */
    private String path;

    /** 是否隐藏 */
    private Boolean hidden;

    /** 重定向 */
    private String redirect;

    /** 组件路径 */
    private String component;

    /** 菜单类型：M 目录 / C 菜单 / F 按钮 */
    private String menuType;

    /** 是否始终显示 */
    private Boolean alwaysShow;

    /** 元信息 */
    private MenuMetaDTO meta;

    /** 子路由 */
    private List<MenuRouterDTO> children;
}
