package com.wateryes.sqllineage.application.iam;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.baomidou.mybatisplus.core.metadata.IPage;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import com.wateryes.sqllineage.domain.iam.model.CommonStatusEnum;
import com.wateryes.sqllineage.domain.iam.model.MenuTypeEnum;
import com.wateryes.sqllineage.domain.shared.BizCode;
import com.wateryes.sqllineage.domain.shared.BusinessException;
import com.wateryes.sqllineage.infrastructure.iam.persistence.entity.SysMenuEntity;
import com.wateryes.sqllineage.infrastructure.iam.persistence.entity.SysRoleMenuEntity;
import com.wateryes.sqllineage.infrastructure.iam.persistence.mapper.SysMenuMapper;
import com.wateryes.sqllineage.infrastructure.iam.persistence.mapper.SysRoleMenuMapper;
import com.wateryes.sqllineage.interfaces.rest.iam.dto.SysMenuTreeVO;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Set;
import java.util.stream.Collectors;

/**
 * 系统菜单用例
 */
@Service
public class SysMenuUseCase {

    private final SysMenuMapper sysMenuMapper;
    private final SysRoleMenuMapper sysRoleMenuMapper;

    public SysMenuUseCase(SysMenuMapper sysMenuMapper, SysRoleMenuMapper sysRoleMenuMapper) {
        this.sysMenuMapper = sysMenuMapper;
        this.sysRoleMenuMapper = sysRoleMenuMapper;
    }

    /**
     * 分页查询菜单树（total 为目录+菜单节点数，不含按钮；按先序扁平分页并保留祖先链）
     *
     * @param pageNum  页码
     * @param pageSize 每页节点数
     * @param menuName 菜单名称关键词（可选）
     * @param status   状态（可选）
     * @return 分页树形结果
     */
    public IPage<SysMenuTreeVO> pageTree(int pageNum, int pageSize, String menuName, String status, String menuType) {
        List<SysMenuEntity> scoped = queryScopedMenus(menuName, status, menuType);
        List<SysMenuTreeVO> fullTree = buildMenuTree(scoped, 0L);
        Map<Long, SysMenuEntity> byId = scoped.stream()
                .collect(Collectors.toMap(SysMenuEntity::getId, menu -> menu, (a, b) -> a));
        List<SysMenuEntity> flatOrdered = flattenPreOrder(fullTree, byId);
        int total = flatOrdered.size();
        int from = Math.max(0, (pageNum - 1) * pageSize);
        if (from >= total) {
            Page<SysMenuTreeVO> empty = new Page<>(pageNum, pageSize, total);
            empty.setRecords(List.of());
            return empty;
        }
        int to = Math.min(from + pageSize, total);
        List<SysMenuEntity> pageSlice = flatOrdered.subList(from, to);
        Set<Long> keepIds = new HashSet<>();
        for (SysMenuEntity item : pageSlice) {
            collectSelfAndAncestors(item.getId(), byId, keepIds);
        }
        List<SysMenuEntity> pageScoped = scoped.stream()
                .filter(menu -> keepIds.contains(menu.getId()))
                .collect(Collectors.toList());
        List<SysMenuTreeVO> pageTree = buildMenuTree(pageScoped, 0L);

        Page<SysMenuTreeVO> page = new Page<>(pageNum, pageSize, total);
        page.setRecords(pageTree);
        return page;
    }

    /**
     * 查询完整菜单树（上级菜单选择器等；不含按钮）
     */
    public List<SysMenuTreeVO> listTreeAll() {
        List<SysMenuEntity> all = sysMenuMapper.selectList(
                manageableMenuWrapper().orderByAsc(SysMenuEntity::getOrderNum));
        return buildMenuTree(all, 0L);
    }

    /**
     * 按 ID 查询菜单
     */
    public SysMenuEntity getById(Long id) {
        SysMenuEntity entity = sysMenuMapper.selectById(id);
        if (entity == null) {
            throw new BusinessException(BizCode.NOT_FOUND, "菜单不存在");
        }
        return entity;
    }

    /**
     * 创建菜单
     */
    @Transactional
    public SysMenuEntity create(SysMenuEntity entity) {
        rejectButtonMenuType(entity.getMenuType());
        if (entity.getMenuName() == null || entity.getMenuName().isBlank()) {
            throw new BusinessException(BizCode.BAD_REQUEST, "菜单名称不能为空");
        }
        if (entity.getStatus() == null) {
            entity.setStatus(CommonStatusEnum.ACTIVE.name());
        }
        if (entity.getParentId() == null) {
            entity.setParentId(0L);
        }
        if (entity.getOrderNum() == null || entity.getOrderNum() <= 0) {
            entity.setOrderNum(resolveNextOrderNum(entity.getParentId()));
        }
        if (entity.getMenuType() == null) {
            entity.setMenuType(MenuTypeEnum.C.name());
        }
        if (entity.getVisible() == null) {
            entity.setVisible(Boolean.TRUE);
        }
        if (entity.getIsFrame() == null) {
            entity.setIsFrame(Boolean.FALSE);
        }
        if (entity.getIsCache() == null) {
            entity.setIsCache(Boolean.TRUE);
        }
        sysMenuMapper.insert(entity);
        return entity;
    }

    /**
     * 更新菜单
     */
    @Transactional
    public SysMenuEntity update(Long id, SysMenuEntity entity) {
        getById(id);
        if (entity.getMenuType() != null) {
            rejectButtonMenuType(entity.getMenuType());
        }
        if (entity.getParentId() != null) {
            validateNoCycle(id, entity.getParentId());
        }
        entity.setId(id);
        sysMenuMapper.updateById(entity);
        return entity;
    }

    /**
     * 删除菜单
     */
    @Transactional
    public void delete(Long id) {
        getById(id);
        long childCount = sysMenuMapper.selectCount(
                new LambdaQueryWrapper<SysMenuEntity>().eq(SysMenuEntity::getParentId, id));
        if (childCount > 0) {
            throw new BusinessException(BizCode.BAD_REQUEST, "存在子菜单，无法删除");
        }
        sysRoleMenuMapper.delete(
                new LambdaQueryWrapper<SysRoleMenuEntity>().eq(SysRoleMenuEntity::getMenuId, id));
        sysMenuMapper.deleteById(id);
    }

    /** 可管理菜单查询条件（排除按钮） */
    private LambdaQueryWrapper<SysMenuEntity> manageableMenuWrapper() {
        return new LambdaQueryWrapper<SysMenuEntity>()
                .ne(SysMenuEntity::getMenuType, MenuTypeEnum.F.name());
    }

    /** 按条件查询可管理菜单并保留关键词匹配节点的祖先链 */
    private List<SysMenuEntity> queryScopedMenus(String menuName, String status, String menuType) {
        LambdaQueryWrapper<SysMenuEntity> wrapper = manageableMenuWrapper();
        if (status != null && !status.isBlank()) {
            wrapper.eq(SysMenuEntity::getStatus, status);
        }
        if (menuType != null && !menuType.isBlank()) {
            if (!MenuTypeEnum.M.name().equals(menuType) && !MenuTypeEnum.C.name().equals(menuType)) {
                throw new BusinessException(BizCode.BAD_REQUEST, "菜单类型须为 M 或 C");
            }
            wrapper.eq(SysMenuEntity::getMenuType, menuType);
        }
        wrapper.orderByAsc(SysMenuEntity::getOrderNum);
        List<SysMenuEntity> all = sysMenuMapper.selectList(wrapper);
        if (menuName == null || menuName.isBlank()) {
            return all;
        }
        return filterMenusWithAncestors(all, menuName.trim());
    }

    /** 保留名称匹配节点及其全部祖先 */
    private List<SysMenuEntity> filterMenusWithAncestors(List<SysMenuEntity> all, String menuName) {
        Map<Long, SysMenuEntity> byId = all.stream()
                .collect(Collectors.toMap(SysMenuEntity::getId, menu -> menu, (a, b) -> a));
        String kw = menuName.toLowerCase();
        Set<Long> keepIds = new HashSet<>();
        for (SysMenuEntity menu : all) {
            if (menu.getMenuName() != null && menu.getMenuName().toLowerCase().contains(kw)) {
                collectSelfAndAncestors(menu.getId(), byId, keepIds);
            }
        }
        return all.stream().filter(menu -> keepIds.contains(menu.getId())).collect(Collectors.toList());
    }

    private void collectSelfAndAncestors(Long id, Map<Long, SysMenuEntity> byId, Set<Long> keepIds) {
        Long current = id;
        while (current != null && current != 0L) {
            keepIds.add(current);
            SysMenuEntity node = byId.get(current);
            if (node == null || node.getParentId() == null || node.getParentId() == 0L) {
                break;
            }
            current = node.getParentId();
        }
    }

    /** 树先序遍历扁平化 */
    private List<SysMenuEntity> flattenPreOrder(List<SysMenuTreeVO> tree, Map<Long, SysMenuEntity> byId) {
        List<SysMenuEntity> result = new ArrayList<>();
        walkPreOrder(tree, byId, result);
        return result;
    }

    private void walkPreOrder(List<SysMenuTreeVO> nodes, Map<Long, SysMenuEntity> byId, List<SysMenuEntity> out) {
        for (SysMenuTreeVO node : nodes) {
            SysMenuEntity entity = byId.get(node.getId());
            if (entity != null) {
                out.add(entity);
            }
            if (node.getChildren() != null && !node.getChildren().isEmpty()) {
                walkPreOrder(node.getChildren(), byId, out);
            }
        }
    }

    /** 由扁平列表构建菜单树 */
    private List<SysMenuTreeVO> buildMenuTree(List<SysMenuEntity> menus, Long parentId) {
        return menus.stream()
                .filter(menu -> Objects.equals(normalizeParentId(menu.getParentId()), parentId))
                .sorted(Comparator.comparing(SysMenuEntity::getOrderNum, Comparator.nullsLast(Integer::compareTo)))
                .map(menu -> {
                    List<SysMenuTreeVO> children = buildMenuTree(menus, menu.getId());
                    return toTreeVO(menu, children.isEmpty() ? null : children);
                })
                .collect(Collectors.toCollection(ArrayList::new));
    }

    /** 禁止在菜单管理维护按钮类型 */
    private void rejectButtonMenuType(String menuType) {
        if (MenuTypeEnum.F.name().equals(menuType)) {
            throw new BusinessException(BizCode.BAD_REQUEST, "按钮类型不在菜单管理维护，请通过角色权限配置");
        }
    }

    /** 校验移动后不会形成环 */
    private void validateNoCycle(Long menuId, Long newParentId) {
        if (newParentId == null || newParentId == 0L) {
            return;
        }
        if (menuId.equals(newParentId)) {
            throw new BusinessException(BizCode.BAD_REQUEST, "上级菜单不能为自身");
        }
        Long current = newParentId;
        while (current != null && current != 0L) {
            if (menuId.equals(current)) {
                throw new BusinessException(BizCode.BAD_REQUEST, "上级菜单不能为自身或子节点");
            }
            SysMenuEntity parent = sysMenuMapper.selectById(current);
            if (parent == null || parent.getParentId() == null || parent.getParentId() == 0L) {
                break;
            }
            current = parent.getParentId();
        }
    }

    private static Long normalizeParentId(Long parentId) {
        return parentId == null ? 0L : parentId;
    }

    /**
     * 计算同级下一个排序号
     *
     * @param parentId 父菜单 ID
     */
    private int resolveNextOrderNum(Long parentId) {
        Long pid = normalizeParentId(parentId);
        SysMenuEntity last = sysMenuMapper.selectOne(
                manageableMenuWrapper()
                        .eq(SysMenuEntity::getParentId, pid)
                        .orderByDesc(SysMenuEntity::getOrderNum)
                        .last("LIMIT 1"));
        if (last == null || last.getOrderNum() == null) {
            return 1;
        }
        return last.getOrderNum() + 1;
    }

    private static SysMenuTreeVO toTreeVO(SysMenuEntity entity, List<SysMenuTreeVO> children) {
        return SysMenuTreeVO.builder()
                .id(entity.getId())
                .parentId(normalizeParentId(entity.getParentId()))
                .menuName(entity.getMenuName())
                .orderNum(entity.getOrderNum())
                .path(entity.getPath())
                .component(entity.getComponent())
                .menuType(entity.getMenuType())
                .visible(entity.getVisible())
                .status(entity.getStatus())
                .perms(entity.getPerms())
                .icon(entity.getIcon())
                .isFrame(entity.getIsFrame())
                .isCache(entity.getIsCache())
                .children(children)
                .build();
    }
}
