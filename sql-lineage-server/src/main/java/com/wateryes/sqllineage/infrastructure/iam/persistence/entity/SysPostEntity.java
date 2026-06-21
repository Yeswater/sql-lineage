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
 * 岗位实体——对应 lineage.sys_post
 */
@TableName("sys_post")
@Data
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class SysPostEntity {

    /** 岗位 ID */
    @TableId(type = IdType.AUTO)
    private Long id;

    /** 岗位编码 */
    @TableField("post_code")
    private String postCode;

    /** 岗位名称 */
    @TableField("post_name")
    private String postName;

    /** 显示顺序 */
    @TableField("order_num")
    private Integer orderNum;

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
