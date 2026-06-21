package com.wateryes.sqllineage.application.iam;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.baomidou.mybatisplus.core.metadata.IPage;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import com.wateryes.sqllineage.domain.iam.model.CommonStatusEnum;
import com.wateryes.sqllineage.domain.iam.model.DataScopeEnum;
import com.wateryes.sqllineage.domain.shared.BizCode;
import com.wateryes.sqllineage.domain.shared.BusinessException;
import com.wateryes.sqllineage.infrastructure.iam.persistence.entity.SysRoleDeptEntity;
import com.wateryes.sqllineage.infrastructure.iam.persistence.entity.SysRoleEntity;
import com.wateryes.sqllineage.infrastructure.iam.persistence.entity.SysRoleMenuEntity;
import com.wateryes.sqllineage.infrastructure.iam.persistence.entity.SysUserRoleEntity;
import com.wateryes.sqllineage.infrastructure.iam.persistence.mapper.SysRoleDeptMapper;
import com.wateryes.sqllineage.infrastructure.iam.persistence.mapper.SysRoleMapper;
import com.wateryes.sqllineage.infrastructure.iam.persistence.mapper.SysRoleMenuMapper;
import com.wateryes.sqllineage.infrastructure.iam.persistence.mapper.SysUserRoleMapper;
import com.wateryes.sqllineage.interfaces.rest.iam.dto.SysRoleDataScopeRequest;
import com.wateryes.sqllineage.interfaces.rest.iam.dto.SysRoleDetailVO;
import com.wateryes.sqllineage.interfaces.rest.iam.dto.SysRoleMenuAssignRequest;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.Collections;
import java.util.List;
import java.util.stream.Collectors;

/**
 * 系统角色用例
 */
@Service
public class SysRoleUseCase {

    private final SysRoleMapper sysRoleMapper;
    private final SysRoleMenuMapper sysRoleMenuMapper;
    private final SysRoleDeptMapper sysRoleDeptMapper;
    private final SysUserRoleMapper sysUserRoleMapper;

    public SysRoleUseCase(SysRoleMapper sysRoleMapper,
                          SysRoleMenuMapper sysRoleMenuMapper,
                          SysRoleDeptMapper sysRoleDeptMapper,
                          SysUserRoleMapper sysUserRoleMapper) {
        this.sysRoleMapper = sysRoleMapper;
        this.sysRoleMenuMapper = sysRoleMenuMapper;
        this.sysRoleDeptMapper = sysRoleDeptMapper;
        this.sysUserRoleMapper = sysUserRoleMapper;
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
     * 查询角色详情（含菜单与数据权限部门）
     */
    public SysRoleDetailVO getDetail(Long id) {
        SysRoleEntity role = getById(id);
        List<Long> menuIds = sysRoleMenuMapper.selectList(
                        new LambdaQueryWrapper<SysRoleMenuEntity>().eq(SysRoleMenuEntity::getRoleId, id))
                .stream()
                .map(SysRoleMenuEntity::getMenuId)
                .collect(Collectors.toList());
        List<Long> deptIds = sysRoleDeptMapper.selectList(
                        new LambdaQueryWrapper<SysRoleDeptEntity>().eq(SysRoleDeptEntity::getRoleId, id))
                .stream()
                .map(SysRoleDeptEntity::getDeptId)
                .collect(Collectors.toList());
        return SysRoleDetailVO.builder()
                .role(role)
                .menuIds(menuIds)
                .deptIds(deptIds)
                .build();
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
     * 分配角色菜单权限
     */
    @Transactional
    public void assignMenus(Long id, SysRoleMenuAssignRequest request) {
        getById(id);
        sysRoleMenuMapper.delete(
                new LambdaQueryWrapper<SysRoleMenuEntity>().eq(SysRoleMenuEntity::getRoleId, id));
        List<Long> menuIds = request.getMenuIds() != null ? request.getMenuIds() : Collections.emptyList();
        for (Long menuId : menuIds) {
            if (menuId == null) {
                continue;
            }
            sysRoleMenuMapper.insert(SysRoleMenuEntity.builder().roleId(id).menuId(menuId).build());
        }
        if (request.getMenuCheckStrictly() != null) {
            SysRoleEntity update = new SysRoleEntity();
            update.setId(id);
            update.setMenuCheckStrictly(request.getMenuCheckStrictly());
            sysRoleMapper.updateById(update);
        }
    }

    /**
     * 配置角色数据权限
     */
    @Transactional
    public void assignDataScope(Long id, SysRoleDataScopeRequest request) {
        getById(id);
        DataScopeEnum scope = DataScopeEnum.fromValue(request.getDataScope());
        SysRoleEntity update = new SysRoleEntity();
        update.setId(id);
        update.setDataScope(scope.name());
        sysRoleMapper.updateById(update);

        sysRoleDeptMapper.delete(
                new LambdaQueryWrapper<SysRoleDeptEntity>().eq(SysRoleDeptEntity::getRoleId, id));
        if (scope == DataScopeEnum.CUSTOM && request.getDeptIds() != null) {
            for (Long deptId : request.getDeptIds()) {
                if (deptId == null) {
                    continue;
                }
                sysRoleDeptMapper.insert(SysRoleDeptEntity.builder().roleId(id).deptId(deptId).build());
            }
        }
    }

    /**
     * 删除角色
     */
    @Transactional
    public void delete(Long id) {
        getById(id);
        sysRoleMenuMapper.delete(
                new LambdaQueryWrapper<SysRoleMenuEntity>().eq(SysRoleMenuEntity::getRoleId, id));
        sysRoleDeptMapper.delete(
                new LambdaQueryWrapper<SysRoleDeptEntity>().eq(SysRoleDeptEntity::getRoleId, id));
        sysUserRoleMapper.delete(
                new LambdaQueryWrapper<SysUserRoleEntity>().eq(SysUserRoleEntity::getRoleId, id));
        sysRoleMapper.deleteById(id);
    }

    /**
     * 查询全部角色
     */
    public List<SysRoleEntity> listAll() {
        return sysRoleMapper.selectList(
                new LambdaQueryWrapper<SysRoleEntity>().orderByAsc(SysRoleEntity::getOrderNum));
    }
}
