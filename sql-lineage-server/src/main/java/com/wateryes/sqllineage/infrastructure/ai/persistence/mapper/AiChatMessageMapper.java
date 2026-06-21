package com.wateryes.sqllineage.infrastructure.ai.persistence.mapper;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import com.wateryes.sqllineage.infrastructure.ai.persistence.entity.AiChatMessageEntity;
import org.apache.ibatis.annotations.Mapper;

/**
 * AiChatMessageEntity Mapper
 */
@Mapper
public interface AiChatMessageMapper extends BaseMapper<AiChatMessageEntity> {
}
