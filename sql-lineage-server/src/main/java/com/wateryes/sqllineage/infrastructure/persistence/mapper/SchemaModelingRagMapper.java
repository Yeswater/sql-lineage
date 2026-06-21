package com.wateryes.sqllineage.infrastructure.persistence.mapper;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import com.wateryes.sqllineage.infrastructure.persistence.entity.SchemaModelingRagEntity;
import org.apache.ibatis.annotations.Mapper;

/**
 * Schema 建模 RAG 案例 Mapper
 */
@Mapper
public interface SchemaModelingRagMapper extends BaseMapper<SchemaModelingRagEntity> {
}
