package com.wateryes.sqllineage.interfaces.rest.iam.dto;

import lombok.Builder;
import lombok.Data;

/**
 * 登录响应
 */
@Data
@Builder
public class LoginResponseDTO {

    /** JWT 令牌 */
    private String token;
}
