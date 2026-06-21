package com.wateryes.sqllineage.infrastructure.iam.persistence.entity;

import com.baomidou.mybatisplus.annotation.TableField;
import com.baomidou.mybatisplus.annotation.TableName;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

/**
 * 用户与岗位关联实体——对应 lineage.sys_user_post
 */
@TableName("sys_user_post")
@Data
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class SysUserPostEntity {

    /** 用户 ID */
    @TableField("user_id")
    private Long userId;

    /** 岗位 ID */
    @TableField("post_id")
    private Long postId;
}
