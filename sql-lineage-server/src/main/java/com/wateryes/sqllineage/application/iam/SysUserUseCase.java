package com.wateryes.sqllineage.application.iam;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.baomidou.mybatisplus.core.metadata.IPage;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import com.wateryes.sqllineage.domain.iam.model.CommonStatusEnum;
import com.wateryes.sqllineage.domain.shared.BizCode;
import com.wateryes.sqllineage.domain.shared.BusinessException;
import com.wateryes.sqllineage.infrastructure.iam.persistence.entity.SysUserEntity;
import com.wateryes.sqllineage.infrastructure.iam.persistence.mapper.SysUserMapper;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/**
 * 系统用户用例
 */
@Service
public class SysUserUseCase {

    private final SysUserMapper sysUserMapper;
    private final PasswordEncoder passwordEncoder;

    public SysUserUseCase(SysUserMapper sysUserMapper, PasswordEncoder passwordEncoder) {
        this.sysUserMapper = sysUserMapper;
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
     * 创建用户
     */
    @Transactional
    public SysUserEntity create(SysUserEntity entity) {
        if (entity.getUsername() == null || entity.getUsername().isBlank()) {
            throw new BusinessException(BizCode.BAD_REQUEST, "用户名不能为空");
        }
        long count = sysUserMapper.selectCount(
                new LambdaQueryWrapper<SysUserEntity>().eq(SysUserEntity::getUsername, entity.getUsername()));
        if (count > 0) {
            throw new BusinessException(BizCode.BAD_REQUEST, "用户名已存在");
        }
        if (entity.getPassword() == null || entity.getPassword().isBlank()) {
            throw new BusinessException(BizCode.BAD_REQUEST, "密码不能为空");
        }
        entity.setPassword(passwordEncoder.encode(entity.getPassword()));
        if (entity.getStatus() == null) {
            entity.setStatus(CommonStatusEnum.ACTIVE.name());
        }
        if (entity.getNickName() == null) {
            entity.setNickName("");
        }
        sysUserMapper.insert(entity);
        entity.setPassword(null);
        return entity;
    }

    /**
     * 更新用户
     */
    @Transactional
    public SysUserEntity update(Long id, SysUserEntity entity) {
        SysUserEntity existing = sysUserMapper.selectById(id);
        if (existing == null) {
            throw new BusinessException(BizCode.NOT_FOUND, "用户不存在");
        }
        entity.setId(id);
        if (entity.getPassword() != null && !entity.getPassword().isBlank()) {
            entity.setPassword(passwordEncoder.encode(entity.getPassword()));
        } else {
            entity.setPassword(existing.getPassword());
        }
        sysUserMapper.updateById(entity);
        entity.setPassword(null);
        return entity;
    }

    /**
     * 删除用户
     */
    @Transactional
    public void delete(Long id) {
        getById(id);
        sysUserMapper.deleteById(id);
    }
}
