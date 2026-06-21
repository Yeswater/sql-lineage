package com.wateryes.sqllineage.infrastructure.security;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.wateryes.sqllineage.domain.iam.model.CommonStatusEnum;
import com.wateryes.sqllineage.infrastructure.iam.persistence.entity.SysApiKeyEntity;
import com.wateryes.sqllineage.infrastructure.iam.persistence.mapper.SysApiKeyMapper;
import jakarta.servlet.FilterChain;
import jakarta.servlet.ServletException;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.security.web.authentication.WebAuthenticationDetailsSource;
import org.springframework.stereotype.Component;
import org.springframework.web.filter.OncePerRequestFilter;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.util.Collections;
import java.util.HexFormat;

/**
 * API Key 认证过滤器：校验 X-Api-Key 请求头（用于 SDK 集成接口）
 */
@Component
@org.springframework.context.annotation.Profile("!test")
public class ApiKeyAuthenticationFilter extends OncePerRequestFilter {

    public static final String API_KEY_HEADER = "X-Api-Key";
    private static final String SQLLINEAGE_API_PREFIX = "/api/v1/sqllineage/";

    private final SysApiKeyMapper sysApiKeyMapper;

    public ApiKeyAuthenticationFilter(SysApiKeyMapper sysApiKeyMapper) {
        this.sysApiKeyMapper = sysApiKeyMapper;
    }

    @Override
    protected boolean shouldNotFilter(HttpServletRequest request) {
        return !request.getRequestURI().startsWith(SQLLINEAGE_API_PREFIX);
    }

    @Override
    protected void doFilterInternal(HttpServletRequest request, HttpServletResponse response,
                                    FilterChain filterChain) throws ServletException, IOException {
        String apiKey = request.getHeader(API_KEY_HEADER);
        if (apiKey == null || apiKey.isBlank()) {
            filterChain.doFilter(request, response);
            return;
        }
        String hash = sha256Hex(apiKey.trim());
        SysApiKeyEntity entity = sysApiKeyMapper.selectOne(
                new LambdaQueryWrapper<SysApiKeyEntity>()
                        .eq(SysApiKeyEntity::getApiKeyHash, hash)
                        .eq(SysApiKeyEntity::getStatus, CommonStatusEnum.ACTIVE.name()));
        if (entity != null && SecurityContextHolder.getContext().getAuthentication() == null) {
            LoginUser apiUser = new LoginUser(0L, null, "api-key:" + entity.getKeyName(), "",
                    Collections.emptySet(), Collections.singleton("api_key"), true);
            UsernamePasswordAuthenticationToken authentication =
                    new UsernamePasswordAuthenticationToken(apiUser, null, apiUser.getAuthorities());
            authentication.setDetails(new WebAuthenticationDetailsSource().buildDetails(request));
            SecurityContextHolder.getContext().setAuthentication(authentication);
        }
        filterChain.doFilter(request, response);
    }

    private static String sha256Hex(String value) {
        try {
            MessageDigest digest = MessageDigest.getInstance("SHA-256");
            byte[] hash = digest.digest(value.getBytes(StandardCharsets.UTF_8));
            return HexFormat.of().formatHex(hash);
        } catch (NoSuchAlgorithmException ex) {
            throw new IllegalStateException("SHA-256 不可用", ex);
        }
    }
}
