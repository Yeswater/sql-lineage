package com.wateryes.sqllineage.infrastructure.security;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.wateryes.sqllineage.domain.iam.model.CommonStatusEnum;
import com.wateryes.sqllineage.infrastructure.iam.persistence.entity.SysMenuEntity;
import com.wateryes.sqllineage.infrastructure.iam.persistence.entity.SysRoleEntity;
import com.wateryes.sqllineage.infrastructure.iam.persistence.entity.SysRoleMenuEntity;
import com.wateryes.sqllineage.infrastructure.iam.persistence.entity.SysUserEntity;
import com.wateryes.sqllineage.infrastructure.iam.persistence.entity.SysUserRoleEntity;
import com.wateryes.sqllineage.infrastructure.iam.persistence.mapper.SysMenuMapper;
import com.wateryes.sqllineage.infrastructure.iam.persistence.mapper.SysRoleMapper;
import com.wateryes.sqllineage.infrastructure.iam.persistence.mapper.SysRoleMenuMapper;
import com.wateryes.sqllineage.infrastructure.iam.persistence.mapper.SysUserMapper;
import com.wateryes.sqllineage.infrastructure.iam.persistence.mapper.SysUserRoleMapper;
import org.springframework.security.core.userdetails.UserDetails;
import org.springframework.security.core.userdetails.UserDetailsService;
import org.springframework.security.core.userdetails.UsernameNotFoundException;
import org.springframework.stereotype.Service;

import java.util.HashSet;
import java.util.List;
import java.util.Set;

/**
 * 从数据库加载用户、角色与权限
 */
@Service
public class UserDetailsServiceImpl implements UserDetailsService {

    private final SysUserMapper sysUserMapper;
    private final SysUserRoleMapper sysUserRoleMapper;
    private final SysRoleMapper sysRoleMapper;
    private final SysRoleMenuMapper sysRoleMenuMapper;
    private final SysMenuMapper sysMenuMapper;

    public UserDetailsServiceImpl(SysUserMapper sysUserMapper,
                                  SysUserRoleMapper sysUserRoleMapper,
                                  SysRoleMapper sysRoleMapper,
                                  SysRoleMenuMapper sysRoleMenuMapper,
                                  SysMenuMapper sysMenuMapper) {
        this.sysUserMapper = sysUserMapper;
        this.sysUserRoleMapper = sysUserRoleMapper;
        this.sysRoleMapper = sysRoleMapper;
        this.sysRoleMenuMapper = sysRoleMenuMapper;
        this.sysMenuMapper = sysMenuMapper;
    }

    @Override
    public UserDetails loadUserByUsername(String username) throws UsernameNotFoundException {
        SysUserEntity user = sysUserMapper.selectOne(
                new LambdaQueryWrapper<SysUserEntity>().eq(SysUserEntity::getUsername, username));
        if (user == null) {
            throw new UsernameNotFoundException("用户不存在: " + username);
        }
        Set<String> roleKeys = new HashSet<>();
        Set<String> permissions = new HashSet<>();
        List<SysUserRoleEntity> userRoles = sysUserRoleMapper.selectList(
                new LambdaQueryWrapper<SysUserRoleEntity>().eq(SysUserRoleEntity::getUserId, user.getId()));
        for (SysUserRoleEntity userRole : userRoles) {
            SysRoleEntity role = sysRoleMapper.selectById(userRole.getRoleId());
            if (role == null || !CommonStatusEnum.ACTIVE.name().equals(role.getStatus())) {
                continue;
            }
            roleKeys.add(role.getRoleKey());
            List<SysRoleMenuEntity> roleMenus = sysRoleMenuMapper.selectList(
                    new LambdaQueryWrapper<SysRoleMenuEntity>().eq(SysRoleMenuEntity::getRoleId, role.getId()));
            for (SysRoleMenuEntity roleMenu : roleMenus) {
                SysMenuEntity menu = sysMenuMapper.selectById(roleMenu.getMenuId());
                if (menu != null && menu.getPerms() != null && !menu.getPerms().isBlank()) {
                    permissions.add(menu.getPerms().trim());
                }
            }
        }
        boolean enabled = CommonStatusEnum.ACTIVE.name().equals(user.getStatus());
        return new LoginUser(user.getId(), user.getDeptId(), user.getUsername(), user.getPassword(),
                permissions, roleKeys, enabled);
    }

    /**
     * 按用户 ID 加载登录用户
     *
     * @param userId 用户 ID
     * @return 登录用户详情
     */
    public LoginUser loadUserById(Long userId) {
        SysUserEntity user = sysUserMapper.selectById(userId);
        if (user == null) {
            throw new UsernameNotFoundException("用户不存在: " + userId);
        }
        return (LoginUser) loadUserByUsername(user.getUsername());
    }
}
