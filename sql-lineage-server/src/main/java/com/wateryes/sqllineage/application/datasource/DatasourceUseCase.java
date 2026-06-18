package com.wateryes.sqllineage.application.datasource;

import com.wateryes.sqllineage.domain.shared.BizCode;
import com.wateryes.sqllineage.domain.shared.BusinessException;
import com.wateryes.sqllineage.infrastructure.persistence.entity.DatasourceEntity;
import com.wateryes.sqllineage.infrastructure.persistence.mapper.DatasourceMapper;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import java.util.List;

/**
 * 数据源用例：CRUD 操作及元数据同步
 *
 * @author wateryes
 */
@Service
public class DatasourceUseCase {

    private final DatasourceMapper datasourceMapper;

    public DatasourceUseCase(DatasourceMapper datasourceMapper) {
        this.datasourceMapper = datasourceMapper;
    }

    /**
     * 查询数据源列表
     */
    public List<DatasourceEntity> listAll() {
        return datasourceMapper.selectList(null);
    }

    /**
     * 根据 ID 查询数据源
     */
    public DatasourceEntity getById(Long id) {
        DatasourceEntity entity = datasourceMapper.selectById(id);
        if (entity == null) {
            throw new BusinessException(BizCode.NOT_FOUND, "数据源不存在");
        }
        return entity;
    }

    /**
     * 创建数据源
     */
    @Transactional
    public DatasourceEntity create(DatasourceEntity entity) {
        entity.setId(null);
        entity.setStatus("ONLINE");
        datasourceMapper.insert(entity);
        return entity;
    }

    /**
     * 更新数据源
     */
    @Transactional
    public DatasourceEntity update(Long id, DatasourceEntity entity) {
        getById(id);
        entity.setId(id);
        datasourceMapper.updateById(entity);
        return datasourceMapper.selectById(id);
    }

    /**
     * 删除数据源
     */
    @Transactional
    public void delete(Long id) {
        getById(id);
        datasourceMapper.deleteById(id);
    }
}
