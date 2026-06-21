package com.wateryes.sqllineage.interfaces.rest.iam.dto;

import lombok.Data;

import java.util.List;

/**
 * 用户保存请求（含 RBAC 关联）
 */
@Data
public class SysUserSaveRequest {

    /** 所属部门 ID */
    private Long deptId;

    /** 登录账号 */
    private String username;

    /** 用户昵称 */
    private String nickName;

    /** 密码（新建必填；更新可选） */
    private String password;

    /** 邮箱 */
    private String email;

    /** 手机号 */
    private String phone;

    /** 头像 */
    private String avatar;

    /** 状态：ACTIVE / DISABLED */
    private String status;

    /** 备注 */
    private String remark;

    /** 角色 ID 列表 */
    private List<Long> roleIds;

    /** 岗位 ID 列表 */
    private List<Long> postIds;
}
