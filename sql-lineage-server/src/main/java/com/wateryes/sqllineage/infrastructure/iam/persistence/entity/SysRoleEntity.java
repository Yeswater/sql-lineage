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
 * 角色实体——对应 lineage.sys_role
 */
@TableName("sys_role")
@Data
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class SysRoleEntity {

    /** 角色 ID */
    @TableId(type = IdType.AUTO)
    private Long id;

    /** 角色名称 */
    @TableField("role_name")
    private String roleName;

    /** 角色权限字符 */
    @TableField("role_key")
    private String roleKey;

    /** 显示顺序 */
    @TableField("order_num")
    private Integer orderNum;

    /** 数据范围：ALL/CUSTOM/DEPT/DEPT_AND_CHILD/SELF */
    @TableField("data_scope")
    private String dataScope;

    /** 菜单树父子是否关联 */
    @TableField("menu_check_strictly")
    private Boolean menuCheckStrictly;

    /** 状态：ACTIVE / DISABLED */
    private String status;

    /** 备注 */
    private String remark;

    /** 创建时间 */
    @TableField(value = "created_at", fill = FieldFill.INSERT)
    private LocalDateTime createdAt;

    /** 更新时间 */
    @TableField(value = "updated_at", fill = FieldFill.INSERT_UPDATE)
    private LocalDateTime updatedAt;
}
