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
 * 字典类型实体——对应 lineage.sys_dict_type
 */
@TableName("sys_dict_type")
@Data
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class SysDictTypeEntity {

    /** 字典类型 ID */
    @TableId(type = IdType.AUTO)
    private Long id;

    /** 字典名称 */
    @TableField("dict_name")
    private String dictName;

    /** 字典类型标识 */
    @TableField("dict_type")
    private String dictType;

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
