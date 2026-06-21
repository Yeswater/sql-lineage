package com.wateryes.sqllineage.interfaces.rest.iam.dto;

import lombok.Data;

/**
 * 用户密码重置请求
 */
@Data
public class SysUserResetPasswordRequest {

    /** 新密码 */
    private String password;
}
