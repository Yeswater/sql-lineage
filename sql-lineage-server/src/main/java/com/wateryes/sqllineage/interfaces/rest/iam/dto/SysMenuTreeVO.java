package com.wateryes.sqllineage.interfaces.rest.iam.dto;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.util.List;

/**
 * 菜单树节点 VO（管理页树形展示）
 */
@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class SysMenuTreeVO {

    /** 菜单 ID */
    private Long id;

    /** 父菜单 ID */
    private Long parentId;

    /** 菜单名称 */
    private String menuName;

    /** 显示顺序 */
    private Integer orderNum;

    /** 路由地址 */
    private String path;

    /** 组件路径 */
    private String component;

    /** 类型：M 目录 / C 菜单 / F 按钮 */
    private String menuType;

    /** 是否显示 */
    private Boolean visible;

    /** 状态：ACTIVE / DISABLED */
    private String status;

    /** 权限标识 */
    private String perms;

    /** 菜单图标 */
    private String icon;

    /** 是否外链 */
    private Boolean isFrame;

    /** 是否缓存 */
    private Boolean isCache;

    /** 子菜单 */
    private List<SysMenuTreeVO> children;
}
