package com.wateryes.sqllineage.infrastructure.persistence.mapper;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import com.wateryes.sqllineage.infrastructure.persistence.entity.DatasourceEntity;
import org.apache.ibatis.annotations.Mapper;

/**
 * 数据源 Mapper
 *
 * @author wateryes
 */
@Mapper
public interface DatasourceMapper extends BaseMapper<DatasourceEntity> {
}
