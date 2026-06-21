package com.wateryes.sqllineage.infrastructure.ai.persistence.mapper;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import com.wateryes.sqllineage.infrastructure.ai.persistence.entity.AiChatSessionEntity;
import org.apache.ibatis.annotations.Mapper;

/**
 * AiChatSessionEntity Mapper
 */
@Mapper
public interface AiChatSessionMapper extends BaseMapper<AiChatSessionEntity> {
}
