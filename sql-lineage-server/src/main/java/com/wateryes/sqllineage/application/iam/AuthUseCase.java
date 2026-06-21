package com.wateryes.sqllineage.application.iam;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.wateryes.sqllineage.domain.iam.model.CommonStatusEnum;
import com.wateryes.sqllineage.domain.iam.model.MenuTypeEnum;
import com.wateryes.sqllineage.domain.shared.BizCode;
import com.wateryes.sqllineage.domain.shared.BusinessException;
import com.wateryes.sqllineage.infrastructure.iam.persistence.entity.SysMenuEntity;
import com.wateryes.sqllineage.infrastructure.iam.persistence.entity.SysRoleMenuEntity;
import com.wateryes.sqllineage.infrastructure.iam.persistence.entity.SysUserEntity;
import com.wateryes.sqllineage.infrastructure.iam.persistence.entity.SysUserRoleEntity;
import com.wateryes.sqllineage.infrastructure.iam.persistence.mapper.SysMenuMapper;
import com.wateryes.sqllineage.infrastructure.iam.persistence.mapper.SysRoleMenuMapper;
import com.wateryes.sqllineage.infrastructure.iam.persistence.mapper.SysUserMapper;
import com.wateryes.sqllineage.infrastructure.iam.persistence.mapper.SysUserRoleMapper;
import com.wateryes.sqllineage.infrastructure.security.JwtTokenProvider;
import com.wateryes.sqllineage.infrastructure.security.LoginUser;
import com.wateryes.sqllineage.infrastructure.security.SecurityUtils;
import com.wateryes.sqllineage.interfaces.rest.iam.dto.LoginResponseDTO;
import com.wateryes.sqllineage.interfaces.rest.iam.dto.MenuMetaDTO;
import com.wateryes.sqllineage.interfaces.rest.iam.dto.MenuRouterDTO;
import com.wateryes.sqllineage.interfaces.rest.iam.dto.UserInfoDTO;
import org.springframework.security.authentication.AuthenticationManager;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.Authentication;
import org.springframework.stereotype.Service;

import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.stream.Collectors;

/**
 * 认证用例：登录、用户信息、动态路由
 */
@Service
public class AuthUseCase {

    private final AuthenticationManager authenticationManager;
    private final JwtTokenProvider jwtTokenProvider;
    private final SysUserMapper sysUserMapper;
    private final SysUserRoleMapper sysUserRoleMapper;
    private final SysRoleMenuMapper sysRoleMenuMapper;
    private final SysMenuMapper sysMenuMapper;

    public AuthUseCase(AuthenticationManager authenticationManager,
                       JwtTokenProvider jwtTokenProvider,
                       SysUserMapper sysUserMapper,
                       SysUserRoleMapper sysUserRoleMapper,
                       SysRoleMenuMapper sysRoleMenuMapper,
                       SysMenuMapper sysMenuMapper) {
        this.authenticationManager = authenticationManager;
        this.jwtTokenProvider = jwtTokenProvider;
        this.sysUserMapper = sysUserMapper;
        this.sysUserRoleMapper = sysUserRoleMapper;
        this.sysRoleMenuMapper = sysRoleMenuMapper;
        this.sysMenuMapper = sysMenuMapper;
    }

    /**
     * 用户登录
     *
     * @param username 登录账号
     * @param password 密码
     * @return 登录响应（含 JWT）
     */
    public LoginResponseDTO login(String username, String password) {
        Authentication authentication = authenticationManager.authenticate(
                new UsernamePasswordAuthenticationToken(username, password));
        LoginUser loginUser = (LoginUser) authentication.getPrincipal();
        String token = jwtTokenProvider.createToken(loginUser.getUserId(), loginUser.getDeptId(), loginUser.getUsername());
        SysUserEntity update = new SysUserEntity();
        update.setId(loginUser.getUserId());
        update.setLoginDate(LocalDateTime.now());
        sysUserMapper.updateById(update);
        return LoginResponseDTO.builder().token(token).build();
    }

    /**
     * 获取当前登录用户信息
     *
     * @return 用户信息
     */
    public UserInfoDTO getInfo() {
        LoginUser loginUser = requireLoginUser();
        SysUserEntity user = sysUserMapper.selectById(loginUser.getUserId());
        if (user == null) {
            throw new BusinessException(BizCode.NOT_FOUND, "用户不存在");
        }
        return UserInfoDTO.builder()
                .userId(user.getId())
                .deptId(user.getDeptId())
                .username(user.getUsername())
                .nickName(user.getNickName())
                .avatar(user.getAvatar())
                .roles(loginUser.getRoleKeys())
                .permissions(loginUser.getPermissions())
                .build();
    }

    /**
     * 获取当前用户可访问的前端路由
     *
     * @return 路由树
     */
    public List<MenuRouterDTO> getRouters() {
        LoginUser loginUser = requireLoginUser();
        Set<Long> menuIds = loadUserMenuIds(loginUser.getUserId());
        if (menuIds.isEmpty()) {
            return List.of();
        }
        List<SysMenuEntity> menus = loadAccessibleMenusWithAncestors(menuIds);
        return buildRouterTree(menus, 0L);
    }

    private LoginUser requireLoginUser() {
        LoginUser loginUser = SecurityUtils.getLoginUser();
        if (loginUser == null) {
            throw new BusinessException(BizCode.UNAUTHORIZED, "未登录");
        }
        return loginUser;
    }

    private Set<Long> loadUserMenuIds(Long userId) {
        List<SysUserRoleEntity> userRoles = sysUserRoleMapper.selectList(
                new LambdaQueryWrapper<SysUserRoleEntity>().eq(SysUserRoleEntity::getUserId, userId));
        Set<Long> menuIds = new HashSet<>();
        for (SysUserRoleEntity userRole : userRoles) {
            List<SysRoleMenuEntity> roleMenus = sysRoleMenuMapper.selectList(
                    new LambdaQueryWrapper<SysRoleMenuEntity>().eq(SysRoleMenuEntity::getRoleId, userRole.getRoleId()));
            menuIds.addAll(roleMenus.stream().map(SysRoleMenuEntity::getMenuId).collect(Collectors.toSet()));
        }
        return menuIds;
    }

    /** 加载用户可访问菜单并补齐祖先节点以构成完整侧栏树 */
    private List<SysMenuEntity> loadAccessibleMenusWithAncestors(Set<Long> menuIds) {
        List<SysMenuEntity> allActive = sysMenuMapper.selectList(
                new LambdaQueryWrapper<SysMenuEntity>()
                        .eq(SysMenuEntity::getStatus, CommonStatusEnum.ACTIVE.name())
                        .in(SysMenuEntity::getMenuType, MenuTypeEnum.M.name(), MenuTypeEnum.C.name())
                        .orderByAsc(SysMenuEntity::getOrderNum));
        Map<Long, SysMenuEntity> byId = allActive.stream()
                .collect(Collectors.toMap(SysMenuEntity::getId, menu -> menu, (a, b) -> a));
        Set<Long> expanded = new HashSet<>();
        for (Long menuId : menuIds) {
            if (!byId.containsKey(menuId)) {
                continue;
            }
            collectMenuAncestors(menuId, byId, expanded);
        }
        return allActive.stream().filter(menu -> expanded.contains(menu.getId())).collect(Collectors.toList());
    }

    /** 自指定菜单向上收集祖先链（已删除节点不在 byId 中，直接终止） */
    private void collectMenuAncestors(Long id, Map<Long, SysMenuEntity> byId, Set<Long> keepIds) {
        Long current = id;
        while (current != null && current != 0L) {
            SysMenuEntity node = byId.get(current);
            if (node == null) {
                break;
            }
            keepIds.add(current);
            if (node.getParentId() == null || node.getParentId() == 0L) {
                break;
            }
            current = node.getParentId();
        }
    }

    private List<MenuRouterDTO> buildRouterTree(List<SysMenuEntity> menus, Long parentId) {
        return menus.stream()
                .filter(menu -> menu.getParentId().equals(parentId))
                .sorted(Comparator.comparing(SysMenuEntity::getOrderNum, Comparator.nullsLast(Integer::compareTo)))
                .map(menu -> {
                    List<MenuRouterDTO> children = buildRouterTree(menus, menu.getId());
                    boolean isMenu = MenuTypeEnum.C.name().equals(menu.getMenuType());
                    boolean isDirectory = MenuTypeEnum.M.name().equals(menu.getMenuType());
                    return MenuRouterDTO.builder()
                            .id(menu.getId())
                            .parentId(menu.getParentId())
                            .name(isMenu ? capitalizePath(menu.getPath()) : null)
                            .path(menu.getPath())
                            .hidden(menu.getVisible() != null && !menu.getVisible())
                            .component(menu.getComponent())
                            .menuType(menu.getMenuType())
                            .alwaysShow(isDirectory || children.size() > 1 ? Boolean.TRUE : null)
                            .meta(MenuMetaDTO.builder()
                                    .title(menu.getMenuName())
                                    .icon(menu.getIcon())
                                    .noCache(menu.getIsCache() != null && !menu.getIsCache())
                                    .link(menu.getIsFrame() != null && menu.getIsFrame() ? menu.getPath() : null)
                                    .build())
                            .children(isDirectory && children.isEmpty() ? new ArrayList<>() : (children.isEmpty() ? null : children))
                            .build();
                })
                .collect(Collectors.toCollection(ArrayList::new));
    }

    private static String capitalizePath(String path) {
        if (path == null || path.isBlank()) {
            return "Index";
        }
        String normalized = path.startsWith("/") ? path.substring(1) : path;
        if (normalized.isEmpty()) {
            return "Index";
        }
        String[] parts = normalized.split("/");
        String last = parts[parts.length - 1];
        return last.substring(0, 1).toUpperCase() + last.substring(1);
    }
}
