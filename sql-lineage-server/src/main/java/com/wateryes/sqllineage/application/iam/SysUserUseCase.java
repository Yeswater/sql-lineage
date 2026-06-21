package com.wateryes.sqllineage.application.iam;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.baomidou.mybatisplus.core.metadata.IPage;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import com.wateryes.sqllineage.domain.iam.model.CommonStatusEnum;
import com.wateryes.sqllineage.domain.shared.BizCode;
import com.wateryes.sqllineage.domain.shared.BusinessException;
import com.wateryes.sqllineage.infrastructure.iam.persistence.entity.SysDeptEntity;
import com.wateryes.sqllineage.infrastructure.iam.persistence.entity.SysUserEntity;
import com.wateryes.sqllineage.infrastructure.iam.persistence.entity.SysUserPostEntity;
import com.wateryes.sqllineage.infrastructure.iam.persistence.entity.SysUserRoleEntity;
import com.wateryes.sqllineage.infrastructure.iam.persistence.mapper.SysDeptMapper;
import com.wateryes.sqllineage.infrastructure.iam.persistence.mapper.SysUserMapper;
import com.wateryes.sqllineage.infrastructure.iam.persistence.mapper.SysUserPostMapper;
import com.wateryes.sqllineage.infrastructure.iam.persistence.mapper.SysUserRoleMapper;
import com.wateryes.sqllineage.interfaces.rest.iam.dto.SysUserDetailVO;
import com.wateryes.sqllineage.interfaces.rest.iam.dto.SysUserSaveRequest;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.Collections;
import java.util.List;
import java.util.stream.Collectors;

/**
 * 系统用户用例
 */
@Service
public class SysUserUseCase {

    private final SysUserMapper sysUserMapper;
    private final SysUserRoleMapper sysUserRoleMapper;
    private final SysUserPostMapper sysUserPostMapper;
    private final SysDeptMapper sysDeptMapper;
    private final PasswordEncoder passwordEncoder;

    public SysUserUseCase(SysUserMapper sysUserMapper,
                          SysUserRoleMapper sysUserRoleMapper,
                          SysUserPostMapper sysUserPostMapper,
                          SysDeptMapper sysDeptMapper,
                          PasswordEncoder passwordEncoder) {
        this.sysUserMapper = sysUserMapper;
        this.sysUserRoleMapper = sysUserRoleMapper;
        this.sysUserPostMapper = sysUserPostMapper;
        this.sysDeptMapper = sysDeptMapper;
        this.passwordEncoder = passwordEncoder;
    }

    /**
     * 分页查询用户
     */
    public IPage<SysUserEntity> page(int pageNum, int pageSize, String keyword) {
        LambdaQueryWrapper<SysUserEntity> wrapper = new LambdaQueryWrapper<>();
        if (keyword != null && !keyword.isBlank()) {
            wrapper.like(SysUserEntity::getUsername, keyword)
                    .or().like(SysUserEntity::getNickName, keyword);
        }
        wrapper.orderByDesc(SysUserEntity::getId);
        return sysUserMapper.selectPage(new Page<>(pageNum, pageSize), wrapper);
    }

    /**
     * 按 ID 查询用户
     */
    public SysUserEntity getById(Long id) {
        SysUserEntity entity = sysUserMapper.selectById(id);
        if (entity == null) {
            throw new BusinessException(BizCode.NOT_FOUND, "用户不存在");
        }
        entity.setPassword(null);
        return entity;
    }

    /**
     * 查询用户详情（含角色、岗位、部门）
     */
    public SysUserDetailVO getDetail(Long id) {
        SysUserEntity user = getById(id);
        List<Long> roleIds = sysUserRoleMapper.selectList(
                        new LambdaQueryWrapper<SysUserRoleEntity>().eq(SysUserRoleEntity::getUserId, id))
                .stream()
                .map(SysUserRoleEntity::getRoleId)
                .collect(Collectors.toList());
        List<Long> postIds = sysUserPostMapper.selectList(
                        new LambdaQueryWrapper<SysUserPostEntity>().eq(SysUserPostEntity::getUserId, id))
                .stream()
                .map(SysUserPostEntity::getPostId)
                .collect(Collectors.toList());
        String deptName = null;
        if (user.getDeptId() != null) {
            SysDeptEntity dept = sysDeptMapper.selectById(user.getDeptId());
            if (dept != null) {
                deptName = dept.getDeptName();
            }
        }
        return SysUserDetailVO.builder()
                .user(user)
                .deptId(user.getDeptId())
                .deptName(deptName)
                .roleIds(roleIds)
                .postIds(postIds)
                .build();
    }

    /**
     * 创建用户
     */
    @Transactional
    public SysUserEntity create(SysUserSaveRequest request) {
        validateSaveRequest(request, true);
        SysUserEntity entity = toEntity(request);
        entity.setPassword(passwordEncoder.encode(request.getPassword()));
        if (entity.getStatus() == null) {
            entity.setStatus(CommonStatusEnum.ACTIVE.name());
        }
        if (entity.getNickName() == null) {
            entity.setNickName("");
        }
        sysUserMapper.insert(entity);
        saveUserRelations(entity.getId(), request.getRoleIds(), request.getPostIds());
        entity.setPassword(null);
        return entity;
    }

    /**
     * 更新用户
     */
    @Transactional
    public SysUserEntity update(Long id, SysUserSaveRequest request) {
        SysUserEntity existing = sysUserMapper.selectById(id);
        if (existing == null) {
            throw new BusinessException(BizCode.NOT_FOUND, "用户不存在");
        }
        validateSaveRequest(request, false);
        SysUserEntity entity = toEntity(request);
        entity.setId(id);
        if (request.getPassword() != null && !request.getPassword().isBlank()) {
            entity.setPassword(passwordEncoder.encode(request.getPassword()));
        } else {
            entity.setPassword(existing.getPassword());
        }
        sysUserMapper.updateById(entity);
        saveUserRelations(id, request.getRoleIds(), request.getPostIds());
        entity.setPassword(null);
        return entity;
    }

    /**
     * 重置用户密码
     */
    @Transactional
    public void resetPassword(Long id, String password) {
        SysUserEntity existing = sysUserMapper.selectById(id);
        if (existing == null) {
            throw new BusinessException(BizCode.NOT_FOUND, "用户不存在");
        }
        if (password == null || password.isBlank()) {
            throw new BusinessException(BizCode.BAD_REQUEST, "密码不能为空");
        }
        SysUserEntity update = new SysUserEntity();
        update.setId(id);
        update.setPassword(passwordEncoder.encode(password));
        sysUserMapper.updateById(update);
    }

    /**
     * 删除用户
     */
    @Transactional
    public void delete(Long id) {
        getById(id);
        sysUserRoleMapper.delete(
                new LambdaQueryWrapper<SysUserRoleEntity>().eq(SysUserRoleEntity::getUserId, id));
        sysUserPostMapper.delete(
                new LambdaQueryWrapper<SysUserPostEntity>().eq(SysUserPostEntity::getUserId, id));
        sysUserMapper.deleteById(id);
    }

    private void validateSaveRequest(SysUserSaveRequest request, boolean creating) {
        if (request.getUsername() == null || request.getUsername().isBlank()) {
            throw new BusinessException(BizCode.BAD_REQUEST, "用户名不能为空");
        }
        if (creating) {
            long count = sysUserMapper.selectCount(
                    new LambdaQueryWrapper<SysUserEntity>().eq(SysUserEntity::getUsername, request.getUsername()));
            if (count > 0) {
                throw new BusinessException(BizCode.BAD_REQUEST, "用户名已存在");
            }
            if (request.getPassword() == null || request.getPassword().isBlank()) {
                throw new BusinessException(BizCode.BAD_REQUEST, "密码不能为空");
            }
        }
    }

    private SysUserEntity toEntity(SysUserSaveRequest request) {
        SysUserEntity entity = new SysUserEntity();
        entity.setDeptId(request.getDeptId());
        entity.setUsername(request.getUsername());
        entity.setNickName(request.getNickName());
        entity.setEmail(request.getEmail());
        entity.setPhone(request.getPhone());
        entity.setAvatar(request.getAvatar());
        entity.setStatus(request.getStatus());
        entity.setRemark(request.getRemark());
        entity.setPassword(request.getPassword());
        return entity;
    }

    private void saveUserRelations(Long userId, List<Long> roleIds, List<Long> postIds) {
        sysUserRoleMapper.delete(
                new LambdaQueryWrapper<SysUserRoleEntity>().eq(SysUserRoleEntity::getUserId, userId));
        sysUserPostMapper.delete(
                new LambdaQueryWrapper<SysUserPostEntity>().eq(SysUserPostEntity::getUserId, userId));
        List<Long> roles = roleIds != null ? roleIds : Collections.emptyList();
        for (Long roleId : roles) {
            if (roleId == null) {
                continue;
            }
            sysUserRoleMapper.insert(SysUserRoleEntity.builder().userId(userId).roleId(roleId).build());
        }
        List<Long> posts = postIds != null ? postIds : Collections.emptyList();
        for (Long postId : posts) {
            if (postId == null) {
                continue;
            }
            sysUserPostMapper.insert(SysUserPostEntity.builder().userId(userId).postId(postId).build());
        }
    }
}
