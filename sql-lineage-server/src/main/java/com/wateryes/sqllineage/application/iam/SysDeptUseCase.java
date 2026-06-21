package com.wateryes.sqllineage.application.iam;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.wateryes.sqllineage.domain.iam.model.CommonStatusEnum;
import com.wateryes.sqllineage.domain.shared.BizCode;
import com.wateryes.sqllineage.domain.shared.BusinessException;
import com.wateryes.sqllineage.infrastructure.iam.persistence.entity.SysDeptEntity;
import com.wateryes.sqllineage.infrastructure.iam.persistence.mapper.SysDeptMapper;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;

/**
 * 系统部门用例
 */
@Service
public class SysDeptUseCase {

    private final SysDeptMapper sysDeptMapper;

    public SysDeptUseCase(SysDeptMapper sysDeptMapper) {
        this.sysDeptMapper = sysDeptMapper;
    }

    /**
     * 查询部门列表
     */
    public List<SysDeptEntity> listAll() {
        return sysDeptMapper.selectList(
                new LambdaQueryWrapper<SysDeptEntity>().orderByAsc(SysDeptEntity::getOrderNum));
    }

    /**
     * 按 ID 查询部门
     */
    public SysDeptEntity getById(Long id) {
        SysDeptEntity entity = sysDeptMapper.selectById(id);
        if (entity == null) {
            throw new BusinessException(BizCode.NOT_FOUND, "部门不存在");
        }
        return entity;
    }

    /**
     * 创建部门
     */
    @Transactional
    public SysDeptEntity create(SysDeptEntity entity) {
        if (entity.getDeptName() == null || entity.getDeptName().isBlank()) {
            throw new BusinessException(BizCode.BAD_REQUEST, "部门名称不能为空");
        }
        if (entity.getStatus() == null) {
            entity.setStatus(CommonStatusEnum.ACTIVE.name());
        }
        if (entity.getParentId() == null) {
            entity.setParentId(0L);
        }
        entity.setAncestors(buildAncestors(entity.getParentId()));
        sysDeptMapper.insert(entity);
        return entity;
    }

    /**
     * 更新部门
     */
    @Transactional
    public SysDeptEntity update(Long id, SysDeptEntity entity) {
        getById(id);
        entity.setId(id);
        sysDeptMapper.updateById(entity);
        return entity;
    }

    /**
     * 删除部门
     */
    @Transactional
    public void delete(Long id) {
        getById(id);
        long childCount = sysDeptMapper.selectCount(
                new LambdaQueryWrapper<SysDeptEntity>().eq(SysDeptEntity::getParentId, id));
        if (childCount > 0) {
            throw new BusinessException(BizCode.BAD_REQUEST, "存在子部门，无法删除");
        }
        sysDeptMapper.deleteById(id);
    }

    /**
     * 根据父部门 ID 生成祖级列表
     *
     * @param parentId 父部门 ID
     * @return 祖级 path，根为 "0"
     */
    private String buildAncestors(Long parentId) {
        if (parentId == null || parentId == 0L) {
            return "0";
        }
        SysDeptEntity parent = sysDeptMapper.selectById(parentId);
        if (parent == null) {
            throw new BusinessException(BizCode.BAD_REQUEST, "父部门不存在");
        }
        String parentAncestors = parent.getAncestors() != null ? parent.getAncestors() : "0";
        return parentAncestors + "," + parentId;
    }
}
