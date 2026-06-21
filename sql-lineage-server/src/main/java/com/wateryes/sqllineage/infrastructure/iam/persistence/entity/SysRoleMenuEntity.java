package com.wateryes.sqllineage.infrastructure.iam.persistence.entity;

import com.baomidou.mybatisplus.annotation.TableField;
import com.baomidou.mybatisplus.annotation.TableName;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

/**
 * 角色与菜单关联实体——对应 lineage.sys_role_menu
 */
@TableName("sys_role_menu")
@Data
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class SysRoleMenuEntity {

    /** 角色 ID */
    @TableField("role_id")
    private Long roleId;

    /** 菜单 ID */
    @TableField("menu_id")
    private Long menuId;
}
