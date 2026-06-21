package com.wateryes.sqllineage.infrastructure.security;

import lombok.Getter;
import org.springframework.security.core.GrantedAuthority;
import org.springframework.security.core.authority.SimpleGrantedAuthority;
import org.springframework.security.core.userdetails.UserDetails;

import java.util.Collection;
import java.util.HashSet;
import java.util.Set;
import java.util.stream.Collectors;

/**
 * 登录用户详情，承载 JWT 认证后的用户上下文
 */
@Getter
public class LoginUser implements UserDetails {

    private final Long userId;
    private final Long deptId;
    private final String username;
    private final String password;
    private final Set<String> permissions;
    private final Set<String> roleKeys;
    private final boolean enabled;

    public LoginUser(Long userId, Long deptId, String username, String password,
                     Set<String> permissions, Set<String> roleKeys, boolean enabled) {
        this.userId = userId;
        this.deptId = deptId;
        this.username = username;
        this.password = password;
        this.permissions = permissions != null ? permissions : new HashSet<>();
        this.roleKeys = roleKeys != null ? roleKeys : new HashSet<>();
        this.enabled = enabled;
    }

    @Override
    public Collection<? extends GrantedAuthority> getAuthorities() {
        Set<GrantedAuthority> authorities = permissions.stream()
                .map(SimpleGrantedAuthority::new)
                .collect(Collectors.toSet());
        roleKeys.forEach(roleKey -> authorities.add(new SimpleGrantedAuthority("ROLE_" + roleKey)));
        return authorities;
    }

    @Override
    public String getPassword() {
        return password;
    }

    @Override
    public String getUsername() {
        return username;
    }

    @Override
    public boolean isAccountNonExpired() {
        return true;
    }

    @Override
    public boolean isAccountNonLocked() {
        return true;
    }

    @Override
    public boolean isCredentialsNonExpired() {
        return true;
    }

    @Override
    public boolean isEnabled() {
        return enabled;
    }
}
