package com.wateryes.sqllineage.infrastructure.iam.persistence.entity;

import com.baomidou.mybatisplus.annotation.TableField;
import com.baomidou.mybatisplus.annotation.TableName;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

/**
 * 用户与角色关联实体——对应 lineage.sys_user_role
 */
@TableName("sys_user_role")
@Data
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class SysUserRoleEntity {

    /** 用户 ID */
    @TableField("user_id")
    private Long userId;

    /** 角色 ID */
    @TableField("role_id")
    private Long roleId;
}
