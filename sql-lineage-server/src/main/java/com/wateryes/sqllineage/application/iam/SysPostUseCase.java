package com.wateryes.sqllineage.application.iam;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.baomidou.mybatisplus.core.metadata.IPage;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import com.wateryes.sqllineage.domain.iam.model.CommonStatusEnum;
import com.wateryes.sqllineage.domain.shared.BizCode;
import com.wateryes.sqllineage.domain.shared.BusinessException;
import com.wateryes.sqllineage.infrastructure.iam.persistence.entity.SysPostEntity;
import com.wateryes.sqllineage.infrastructure.iam.persistence.mapper.SysPostMapper;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;

/**
 * 系统岗位用例
 */
@Service
public class SysPostUseCase {

    private final SysPostMapper sysPostMapper;

    public SysPostUseCase(SysPostMapper sysPostMapper) {
        this.sysPostMapper = sysPostMapper;
    }

    /**
     * 分页查询岗位
     */
    public IPage<SysPostEntity> page(int pageNum, int pageSize, String keyword) {
        LambdaQueryWrapper<SysPostEntity> wrapper = new LambdaQueryWrapper<>();
        if (keyword != null && !keyword.isBlank()) {
            wrapper.like(SysPostEntity::getPostName, keyword)
                    .or().like(SysPostEntity::getPostCode, keyword);
        }
        wrapper.orderByAsc(SysPostEntity::getOrderNum);
        return sysPostMapper.selectPage(new Page<>(pageNum, pageSize), wrapper);
    }

    /**
     * 查询全部岗位
     */
    public List<SysPostEntity> listAll() {
        return sysPostMapper.selectList(
                new LambdaQueryWrapper<SysPostEntity>().orderByAsc(SysPostEntity::getOrderNum));
    }

    /**
     * 按 ID 查询岗位
     */
    public SysPostEntity getById(Long id) {
        SysPostEntity entity = sysPostMapper.selectById(id);
        if (entity == null) {
            throw new BusinessException(BizCode.NOT_FOUND, "岗位不存在");
        }
        return entity;
    }

    /**
     * 创建岗位
     */
    @Transactional
    public SysPostEntity create(SysPostEntity entity) {
        if (entity.getPostCode() == null || entity.getPostCode().isBlank()) {
            throw new BusinessException(BizCode.BAD_REQUEST, "岗位编码不能为空");
        }
        if (entity.getStatus() == null) {
            entity.setStatus(CommonStatusEnum.ACTIVE.name());
        }
        sysPostMapper.insert(entity);
        return entity;
    }

    /**
     * 更新岗位
     */
    @Transactional
    public SysPostEntity update(Long id, SysPostEntity entity) {
        getById(id);
        entity.setId(id);
        sysPostMapper.updateById(entity);
        return entity;
    }

    /**
     * 删除岗位
     */
    @Transactional
    public void delete(Long id) {
        getById(id);
        sysPostMapper.deleteById(id);
    }
}
