package com.wateryes.sqllineage.application.datasource;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.wateryes.sqllineage.domain.shared.BizCode;
import com.wateryes.sqllineage.domain.shared.BusinessException;
import com.wateryes.sqllineage.infrastructure.persistence.entity.DatasourceEntity;
import com.wateryes.sqllineage.infrastructure.persistence.mapper.DatasourceMapper;
import jakarta.annotation.PostConstruct;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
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

    private static final Logger log = LoggerFactory.getLogger(DatasourceUseCase.class);

    private final DatasourceMapper datasourceMapper;

    public DatasourceUseCase(DatasourceMapper datasourceMapper) {
        this.datasourceMapper = datasourceMapper;
    }

    /**
     * 应用启动时自动初始化演示数据源（如不存在）
     */
    @PostConstruct
    public void initDemoDataSource() {
        try {
            LambdaQueryWrapper<DatasourceEntity> wrapper = new LambdaQueryWrapper<>();
            wrapper.eq(DatasourceEntity::getName, "内置-演示数据源");
            boolean exists = datasourceMapper.selectCount(wrapper) > 0;
            if (!exists) {
                DatasourceEntity demo = DatasourceEntity.builder()
                        .name("内置-演示数据源")
                        .type("PostgreSQL")
                        .host("localhost")
                        .port(5432)
                        .databaseName("sql_lineage")
                        .username("lineage")
                        .password("lineage@2024")
                        .status("ONLINE")
                        .build();
                datasourceMapper.insert(demo);
                log.info("内置演示数据源已初始化: id={}", demo.getId());
            } else {
                log.debug("内置演示数据源已存在，跳过初始化");
            }
        } catch (Exception e) {
            log.warn("内置演示数据源初始化失败（非关键错误，可手动创建）: {}", e.getMessage());
        }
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
