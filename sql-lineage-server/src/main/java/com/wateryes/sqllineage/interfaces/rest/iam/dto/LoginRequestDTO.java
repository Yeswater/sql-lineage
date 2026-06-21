package com.wateryes.sqllineage.interfaces.rest.iam.dto;

import lombok.Data;

/**
 * 登录请求
 */
@Data
public class LoginRequestDTO {

    /** 登录账号 */
    private String username;

    /** 密码 */
    private String password;
}
