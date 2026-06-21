package com.wateryes.sqllineage.infrastructure.security;

import io.jsonwebtoken.Claims;
import io.jsonwebtoken.Jwts;
import io.jsonwebtoken.io.Decoders;
import io.jsonwebtoken.security.Keys;
import org.springframework.stereotype.Component;

import javax.crypto.SecretKey;
import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.util.Date;

/**
 * JWT 令牌创建与解析
 */
@Component
public class JwtTokenProvider {

    private final JwtProperties jwtProperties;
    private final SecretKey secretKey;

    public JwtTokenProvider(JwtProperties jwtProperties) {
        this.jwtProperties = jwtProperties;
        this.secretKey = buildSecretKey(jwtProperties.getSecret());
    }

    /**
     * 创建 JWT 令牌
     *
     * @param userId 用户 ID
     * @param deptId 部门 ID
     * @param username 登录账号
     * @return JWT 字符串
     */
    public String createToken(Long userId, Long deptId, String username) {
        Date now = new Date();
        Date expiry = new Date(now.getTime() + jwtProperties.getExpiration());
        return Jwts.builder()
                .subject(username)
                .claim("userId", userId)
                .claim("deptId", deptId)
                .issuedAt(now)
                .expiration(expiry)
                .signWith(secretKey)
                .compact();
    }

    /**
     * 解析 JWT 并返回 Claims
     *
     * @param token JWT 字符串
     * @return Claims
     */
    public Claims parseToken(String token) {
        return Jwts.parser()
                .verifyWith(secretKey)
                .build()
                .parseSignedClaims(token)
                .getPayload();
    }

    /**
     * 从令牌中提取用户 ID
     *
     * @param token JWT 字符串
     * @return 用户 ID
     */
    public Long getUserId(String token) {
        Claims claims = parseToken(token);
        Object userId = claims.get("userId");
        if (userId instanceof Number number) {
            return number.longValue();
        }
        return null;
    }

    /**
     * 从令牌中提取部门 ID
     *
     * @param token JWT 字符串
     * @return 部门 ID
     */
    public Long getDeptId(String token) {
        Claims claims = parseToken(token);
        Object deptId = claims.get("deptId");
        if (deptId instanceof Number number) {
            return number.longValue();
        }
        return null;
    }

    /**
     * 从令牌中提取登录账号
     *
     * @param token JWT 字符串
     * @return 登录账号
     */
    public String getUsername(String token) {
        return parseToken(token).getSubject();
    }

    private static SecretKey buildSecretKey(String secret) {
        byte[] keyBytes;
        try {
            keyBytes = Decoders.BASE64.decode(secret);
        } catch (Exception ex) {
            try {
                MessageDigest digest = MessageDigest.getInstance("SHA-256");
                keyBytes = digest.digest(secret.getBytes(StandardCharsets.UTF_8));
            } catch (NoSuchAlgorithmException algorithmException) {
                throw new IllegalStateException("SHA-256 不可用", algorithmException);
            }
        }
        return Keys.hmacShaKeyFor(keyBytes);
    }
}
