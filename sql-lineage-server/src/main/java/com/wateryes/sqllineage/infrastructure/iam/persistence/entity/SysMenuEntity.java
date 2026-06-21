package com.wateryes.sqllineage.infrastructure.iam.persistence.entity;

import com.baomidou.mybatisplus.annotation.FieldFill;
import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableField;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.time.LocalDateTime;

/**
 * 菜单权限实体——对应 lineage.sys_menu
 */
@TableName("sys_menu")
@Data
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class SysMenuEntity {

    /** 菜单 ID */
    @TableId(type = IdType.AUTO)
    private Long id;

    /** 父菜单 ID */
    @TableField("parent_id")
    private Long parentId;

    /** 菜单名称 */
    @TableField("menu_name")
    private String menuName;

    /** 显示顺序 */
    @TableField("order_num")
    private Integer orderNum;

    /** 路由地址 */
    private String path;

    /** 组件路径 */
    private String component;

    /** 路由参数 */
    @TableField("query_param")
    private String queryParam;

    /** 类型：M 目录 / C 菜单 / F 按钮 */
    @TableField("menu_type")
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
    @TableField("is_frame")
    private Boolean isFrame;

    /** 是否缓存 */
    @TableField("is_cache")
    private Boolean isCache;

    /** 创建时间 */
    @TableField(value = "created_at", fill = FieldFill.INSERT)
    private LocalDateTime createdAt;

    /** 更新时间 */
    @TableField(value = "updated_at", fill = FieldFill.INSERT_UPDATE)
    private LocalDateTime updatedAt;
}
