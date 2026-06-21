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
 * 部门实体——对应 lineage.sys_dept
 */
@TableName("sys_dept")
@Data
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class SysDeptEntity {

    /** 部门 ID */
    @TableId(type = IdType.AUTO)
    private Long id;

    /** 父部门 ID，根为 0 */
    @TableField("parent_id")
    private Long parentId;

    /** 祖级列表，逗号分隔 */
    private String ancestors;

    /** 部门名称 */
    @TableField("dept_name")
    private String deptName;

    /** 显示顺序 */
    @TableField("order_num")
    private Integer orderNum;

    /** 负责人 */
    private String leader;

    /** 联系电话 */
    private String phone;

    /** 邮箱 */
    private String email;

    /** 状态：ACTIVE / DISABLED */
    private String status;

    /** 创建时间 */
    @TableField(value = "created_at", fill = FieldFill.INSERT)
    private LocalDateTime createdAt;

    /** 更新时间 */
    @TableField(value = "updated_at", fill = FieldFill.INSERT_UPDATE)
    private LocalDateTime updatedAt;
}
