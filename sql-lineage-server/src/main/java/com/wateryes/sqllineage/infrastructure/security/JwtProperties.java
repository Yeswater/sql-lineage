package com.wateryes.sqllineage.infrastructure.security;

import lombok.Data;
import org.springframework.boot.context.properties.ConfigurationProperties;

/**
 * JWT 配置属性
 */
@Data
@ConfigurationProperties(prefix = "sqllineage.security.jwt")
public class JwtProperties {

    /** JWT 签名密钥 */
    private String secret = "change-me";

    /** 过期时间（毫秒） */
    private long expiration = 86400000L;
}
