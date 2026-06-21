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
 * 系统用户实体——对应 lineage.sys_user
 */
@TableName("sys_user")
@Data
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class SysUserEntity {

    /** 用户 ID */
    @TableId(type = IdType.AUTO)
    private Long id;

    /** 所属部门 ID */
    @TableField("dept_id")
    private Long deptId;

    /** 登录账号 */
    private String username;

    /** 用户昵称 */
    @TableField("nick_name")
    private String nickName;

    /** BCrypt 加密密码 */
    private String password;

    /** 邮箱 */
    private String email;

    /** 手机号 */
    private String phone;

    /** 头像地址 */
    private String avatar;

    /** 状态：ACTIVE / DISABLED */
    private String status;

    /** 最后登录 IP */
    @TableField("login_ip")
    private String loginIp;

    /** 最后登录时间 */
    @TableField("login_date")
    private LocalDateTime loginDate;

    /** 备注 */
    private String remark;

    /** 创建时间 */
    @TableField(value = "created_at", fill = FieldFill.INSERT)
    private LocalDateTime createdAt;

    /** 更新时间 */
    @TableField(value = "updated_at", fill = FieldFill.INSERT_UPDATE)
    private LocalDateTime updatedAt;
}
