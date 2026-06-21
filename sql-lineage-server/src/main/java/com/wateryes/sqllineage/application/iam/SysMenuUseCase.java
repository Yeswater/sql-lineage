package com.wateryes.sqllineage.application.iam;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.wateryes.sqllineage.domain.iam.model.CommonStatusEnum;
import com.wateryes.sqllineage.domain.iam.model.MenuTypeEnum;
import com.wateryes.sqllineage.domain.shared.BizCode;
import com.wateryes.sqllineage.domain.shared.BusinessException;
import com.wateryes.sqllineage.infrastructure.iam.persistence.entity.SysMenuEntity;
import com.wateryes.sqllineage.infrastructure.iam.persistence.mapper.SysMenuMapper;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;

/**
 * 系统菜单用例
 */
@Service
public class SysMenuUseCase {

    private final SysMenuMapper sysMenuMapper;

    public SysMenuUseCase(SysMenuMapper sysMenuMapper) {
        this.sysMenuMapper = sysMenuMapper;
    }

    /**
     * 查询菜单树形列表
     */
    public List<SysMenuEntity> listTree() {
        List<SysMenuEntity> menus = sysMenuMapper.selectList(
                new LambdaQueryWrapper<SysMenuEntity>().orderByAsc(SysMenuEntity::getOrderNum));
        return menus;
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
        if (entity.getMenuName() == null || entity.getMenuName().isBlank()) {
            throw new BusinessException(BizCode.BAD_REQUEST, "菜单名称不能为空");
        }
        if (entity.getStatus() == null) {
            entity.setStatus(CommonStatusEnum.ACTIVE.name());
        }
        if (entity.getParentId() == null) {
            entity.setParentId(0L);
        }
        if (entity.getOrderNum() == null) {
            entity.setOrderNum(0);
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
        sysMenuMapper.deleteById(id);
    }
}
