package com.wateryes.sqllineage.infrastructure.ai.persistence.mapper;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import com.wateryes.sqllineage.infrastructure.ai.persistence.entity.AiModelEntity;
import org.apache.ibatis.annotations.Mapper;

/**
 * AiModelEntity Mapper
 */
@Mapper
public interface AiModelMapper extends BaseMapper<AiModelEntity> {
}
