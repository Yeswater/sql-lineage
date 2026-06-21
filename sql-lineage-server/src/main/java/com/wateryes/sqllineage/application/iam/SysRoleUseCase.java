package com.wateryes.sqllineage.application.iam;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.baomidou.mybatisplus.core.metadata.IPage;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import com.wateryes.sqllineage.domain.iam.model.CommonStatusEnum;
import com.wateryes.sqllineage.domain.iam.model.DataScopeEnum;
import com.wateryes.sqllineage.domain.shared.BizCode;
import com.wateryes.sqllineage.domain.shared.BusinessException;
import com.wateryes.sqllineage.infrastructure.iam.persistence.entity.SysRoleEntity;
import com.wateryes.sqllineage.infrastructure.iam.persistence.mapper.SysRoleMapper;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/**
 * 系统角色用例
 */
@Service
public class SysRoleUseCase {

    private final SysRoleMapper sysRoleMapper;

    public SysRoleUseCase(SysRoleMapper sysRoleMapper) {
        this.sysRoleMapper = sysRoleMapper;
    }

    /**
     * 分页查询角色
     */
    public IPage<SysRoleEntity> page(int pageNum, int pageSize, String keyword) {
        LambdaQueryWrapper<SysRoleEntity> wrapper = new LambdaQueryWrapper<>();
        if (keyword != null && !keyword.isBlank()) {
            wrapper.like(SysRoleEntity::getRoleName, keyword)
                    .or().like(SysRoleEntity::getRoleKey, keyword);
        }
        wrapper.orderByAsc(SysRoleEntity::getOrderNum);
        return sysRoleMapper.selectPage(new Page<>(pageNum, pageSize), wrapper);
    }

    /**
     * 按 ID 查询角色
     */
    public SysRoleEntity getById(Long id) {
        SysRoleEntity entity = sysRoleMapper.selectById(id);
        if (entity == null) {
            throw new BusinessException(BizCode.NOT_FOUND, "角色不存在");
        }
        return entity;
    }

    /**
     * 创建角色
     */
    @Transactional
    public SysRoleEntity create(SysRoleEntity entity) {
        if (entity.getRoleKey() == null || entity.getRoleKey().isBlank()) {
            throw new BusinessException(BizCode.BAD_REQUEST, "角色标识不能为空");
        }
        if (entity.getStatus() == null) {
            entity.setStatus(CommonStatusEnum.ACTIVE.name());
        }
        if (entity.getOrderNum() == null) {
            entity.setOrderNum(0);
        }
        if (entity.getDataScope() == null) {
            entity.setDataScope(DataScopeEnum.ALL.name());
        }
        if (entity.getMenuCheckStrictly() == null) {
            entity.setMenuCheckStrictly(Boolean.TRUE);
        }
        sysRoleMapper.insert(entity);
        return entity;
    }

    /**
     * 更新角色
     */
    @Transactional
    public SysRoleEntity update(Long id, SysRoleEntity entity) {
        getById(id);
        entity.setId(id);
        sysRoleMapper.updateById(entity);
        return entity;
    }

    /**
     * 删除角色
     */
    @Transactional
    public void delete(Long id) {
        getById(id);
        sysRoleMapper.deleteById(id);
    }

    /**
     * 查询全部角色
     */
    public java.util.List<SysRoleEntity> listAll() {
        return sysRoleMapper.selectList(
                new LambdaQueryWrapper<SysRoleEntity>().orderByAsc(SysRoleEntity::getOrderNum));
    }
}
