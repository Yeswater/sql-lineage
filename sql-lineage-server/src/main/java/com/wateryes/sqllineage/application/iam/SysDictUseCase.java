package com.wateryes.sqllineage.application.iam;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.baomidou.mybatisplus.core.metadata.IPage;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import com.wateryes.sqllineage.domain.iam.model.CommonStatusEnum;
import com.wateryes.sqllineage.domain.shared.BizCode;
import com.wateryes.sqllineage.domain.shared.BusinessException;
import com.wateryes.sqllineage.infrastructure.iam.persistence.entity.SysDictDataEntity;
import com.wateryes.sqllineage.infrastructure.iam.persistence.entity.SysDictTypeEntity;
import com.wateryes.sqllineage.infrastructure.iam.persistence.mapper.SysDictDataMapper;
import com.wateryes.sqllineage.infrastructure.iam.persistence.mapper.SysDictTypeMapper;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;

/**
 * 系统字典用例
 */
@Service
public class SysDictUseCase {

    private final SysDictTypeMapper sysDictTypeMapper;
    private final SysDictDataMapper sysDictDataMapper;

    public SysDictUseCase(SysDictTypeMapper sysDictTypeMapper, SysDictDataMapper sysDictDataMapper) {
        this.sysDictTypeMapper = sysDictTypeMapper;
        this.sysDictDataMapper = sysDictDataMapper;
    }

    /**
     * 分页查询字典类型
     */
    public IPage<SysDictTypeEntity> pageTypes(int pageNum, int pageSize, String keyword) {
        LambdaQueryWrapper<SysDictTypeEntity> wrapper = new LambdaQueryWrapper<>();
        if (keyword != null && !keyword.isBlank()) {
            wrapper.like(SysDictTypeEntity::getDictName, keyword)
                    .or().like(SysDictTypeEntity::getDictType, keyword);
        }
        wrapper.orderByDesc(SysDictTypeEntity::getId);
        return sysDictTypeMapper.selectPage(new Page<>(pageNum, pageSize), wrapper);
    }

    /**
     * 按字典类型查询字典数据
     */
    public List<SysDictDataEntity> listDataByType(String dictType) {
        return sysDictDataMapper.selectList(
                new LambdaQueryWrapper<SysDictDataEntity>()
                        .eq(SysDictDataEntity::getDictType, dictType)
                        .orderByAsc(SysDictDataEntity::getOrderNum));
    }

    /**
     * 按 ID 查询字典类型
     */
    public SysDictTypeEntity getTypeById(Long id) {
        SysDictTypeEntity entity = sysDictTypeMapper.selectById(id);
        if (entity == null) {
            throw new BusinessException(BizCode.NOT_FOUND, "字典类型不存在");
        }
        return entity;
    }

    /**
     * 创建字典类型
     */
    @Transactional
    public SysDictTypeEntity createType(SysDictTypeEntity entity) {
        if (entity.getDictType() == null || entity.getDictType().isBlank()) {
            throw new BusinessException(BizCode.BAD_REQUEST, "字典类型标识不能为空");
        }
        if (entity.getStatus() == null) {
            entity.setStatus(CommonStatusEnum.ACTIVE.name());
        }
        sysDictTypeMapper.insert(entity);
        return entity;
    }

    /**
     * 更新字典类型
     */
    @Transactional
    public SysDictTypeEntity updateType(Long id, SysDictTypeEntity entity) {
        getTypeById(id);
        entity.setId(id);
        sysDictTypeMapper.updateById(entity);
        return entity;
    }

    /**
     * 删除字典类型
     */
    @Transactional
    public void deleteType(Long id) {
        SysDictTypeEntity type = getTypeById(id);
        sysDictTypeMapper.deleteById(id);
        sysDictDataMapper.delete(
                new LambdaQueryWrapper<SysDictDataEntity>().eq(SysDictDataEntity::getDictType, type.getDictType()));
    }

    /**
     * 创建字典数据
     */
    @Transactional
    public SysDictDataEntity createData(SysDictDataEntity entity) {
        if (entity.getDictType() == null || entity.getDictType().isBlank()) {
            throw new BusinessException(BizCode.BAD_REQUEST, "字典类型不能为空");
        }
        if (entity.getStatus() == null) {
            entity.setStatus(CommonStatusEnum.ACTIVE.name());
        }
        sysDictDataMapper.insert(entity);
        return entity;
    }

    /**
     * 更新字典数据
     */
    @Transactional
    public SysDictDataEntity updateData(Long id, SysDictDataEntity entity) {
        SysDictDataEntity existing = sysDictDataMapper.selectById(id);
        if (existing == null) {
            throw new BusinessException(BizCode.NOT_FOUND, "字典数据不存在");
        }
        entity.setId(id);
        sysDictDataMapper.updateById(entity);
        return entity;
    }

    /**
     * 删除字典数据
     */
    @Transactional
    public void deleteData(Long id) {
        if (sysDictDataMapper.selectById(id) == null) {
            throw new BusinessException(BizCode.NOT_FOUND, "字典数据不存在");
        }
        sysDictDataMapper.deleteById(id);
    }
}
