package com.wateryes.sqllineage.application.iam;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.wateryes.sqllineage.domain.iam.model.DataScopeEnum;
import com.wateryes.sqllineage.infrastructure.iam.persistence.entity.SysDeptEntity;
import com.wateryes.sqllineage.infrastructure.iam.persistence.entity.SysRoleDeptEntity;
import com.wateryes.sqllineage.infrastructure.iam.persistence.entity.SysRoleEntity;
import com.wateryes.sqllineage.infrastructure.iam.persistence.entity.SysUserRoleEntity;
import com.wateryes.sqllineage.infrastructure.iam.persistence.mapper.SysDeptMapper;
import com.wateryes.sqllineage.infrastructure.iam.persistence.mapper.SysRoleDeptMapper;
import com.wateryes.sqllineage.infrastructure.iam.persistence.mapper.SysRoleMapper;
import com.wateryes.sqllineage.infrastructure.iam.persistence.mapper.SysUserRoleMapper;
import com.wateryes.sqllineage.infrastructure.security.LoginUser;
import com.wateryes.sqllineage.infrastructure.security.SecurityUtils;
import org.aspectj.lang.annotation.After;
import org.aspectj.lang.annotation.Aspect;
import org.aspectj.lang.annotation.Before;
import org.springframework.stereotype.Component;

import java.util.HashSet;
import java.util.List;
import java.util.Set;

/**
 * 数据权限切面：根据角色 data_scope 写入 ThreadLocal 过滤条件
 */
@Aspect
@Component
public class DataScopeAspect {

    private final SysUserRoleMapper sysUserRoleMapper;
    private final SysRoleMapper sysRoleMapper;
    private final SysRoleDeptMapper sysRoleDeptMapper;
    private final SysDeptMapper sysDeptMapper;

    public DataScopeAspect(SysUserRoleMapper sysUserRoleMapper,
                           SysRoleMapper sysRoleMapper,
                           SysRoleDeptMapper sysRoleDeptMapper,
                           SysDeptMapper sysDeptMapper) {
        this.sysUserRoleMapper = sysUserRoleMapper;
        this.sysRoleMapper = sysRoleMapper;
        this.sysRoleDeptMapper = sysRoleDeptMapper;
        this.sysDeptMapper = sysDeptMapper;
    }

    /**
     * 方法执行前计算数据范围并写入 ThreadLocal
     */
    @Before("@annotation(dataScope)")
    public void before(DataScope dataScope) {
        LoginUser loginUser = SecurityUtils.getLoginUser();
        if (loginUser == null) {
            return;
        }
        if (loginUser.getRoleKeys().contains("admin")) {
            DataScopeContext.setAllData(true);
            return;
        }
        List<SysUserRoleEntity> userRoles = sysUserRoleMapper.selectList(
                new LambdaQueryWrapper<SysUserRoleEntity>().eq(SysUserRoleEntity::getUserId, loginUser.getUserId()));
        Set<Long> deptIds = new HashSet<>();
        boolean allData = false;
        boolean selfOnly = false;
        for (SysUserRoleEntity userRole : userRoles) {
            SysRoleEntity role = sysRoleMapper.selectById(userRole.getRoleId());
            if (role == null) {
                continue;
            }
            DataScopeEnum scope = DataScopeEnum.fromValue(role.getDataScope());
            switch (scope) {
                case ALL -> allData = true;
                case CUSTOM -> deptIds.addAll(loadCustomDeptIds(role.getId()));
                case DEPT -> {
                    if (loginUser.getDeptId() != null) {
                        deptIds.add(loginUser.getDeptId());
                    }
                }
                case DEPT_AND_CHILD -> {
                    if (loginUser.getDeptId() != null) {
                        deptIds.add(loginUser.getDeptId());
                        deptIds.addAll(loadChildDeptIds(loginUser.getDeptId()));
                    }
                }
                case SELF -> selfOnly = true;
                default -> {
                }
            }
        }
        if (allData) {
            DataScopeContext.setAllData(true);
            return;
        }
        if (selfOnly) {
            DataScopeContext.setUserId(loginUser.getUserId());
        }
        DataScopeContext.setDeptIds(deptIds);
    }

    /**
     * 方法执行后清理 ThreadLocal
     */
    @After("@annotation(dataScope)")
    public void after(DataScope dataScope) {
        DataScopeContext.clear();
    }

    private Set<Long> loadCustomDeptIds(Long roleId) {
        List<SysRoleDeptEntity> roleDepts = sysRoleDeptMapper.selectList(
                new LambdaQueryWrapper<SysRoleDeptEntity>().eq(SysRoleDeptEntity::getRoleId, roleId));
        Set<Long> ids = new HashSet<>();
        for (SysRoleDeptEntity roleDept : roleDepts) {
            ids.add(roleDept.getDeptId());
        }
        return ids;
    }

    private Set<Long> loadChildDeptIds(Long deptId) {
        List<SysDeptEntity> depts = sysDeptMapper.selectList(
                new LambdaQueryWrapper<SysDeptEntity>()
                        .like(SysDeptEntity::getAncestors, "," + deptId)
                        .or()
                        .likeRight(SysDeptEntity::getAncestors, deptId + ","));
        Set<Long> ids = new HashSet<>();
        for (SysDeptEntity dept : depts) {
            ids.add(dept.getId());
        }
        return ids;
    }
}
