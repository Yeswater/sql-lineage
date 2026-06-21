package com.wateryes.sqllineage.infrastructure.iam.persistence.entity;

import com.baomidou.mybatisplus.annotation.TableField;
import com.baomidou.mybatisplus.annotation.TableName;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

/**
 * 角色与部门关联实体——对应 lineage.sys_role_dept
 */
@TableName("sys_role_dept")
@Data
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class SysRoleDeptEntity {

    /** 角色 ID */
    @TableField("role_id")
    private Long roleId;

    /** 部门 ID */
    @TableField("dept_id")
    private Long deptId;
}
