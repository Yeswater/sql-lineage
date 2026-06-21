package com.wateryes.sqllineage.interfaces.rest.iam.dto;

import lombok.Builder;
import lombok.Data;

import java.util.List;
import java.util.Set;

/**
 * 当前用户信息
 */
@Data
@Builder
public class UserInfoDTO {

    /** 用户 ID */
    private Long userId;

    /** 部门 ID */
    private Long deptId;

    /** 登录账号 */
    private String username;

    /** 昵称 */
    private String nickName;

    /** 头像 */
    private String avatar;

    /** 角色标识列表 */
    private Set<String> roles;

    /** 权限标识列表 */
    private Set<String> permissions;
}
