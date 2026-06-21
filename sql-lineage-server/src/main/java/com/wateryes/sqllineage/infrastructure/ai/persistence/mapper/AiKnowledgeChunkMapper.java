package com.wateryes.sqllineage.infrastructure.ai.persistence.mapper;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import com.wateryes.sqllineage.infrastructure.ai.persistence.entity.AiKnowledgeChunkEntity;
import org.apache.ibatis.annotations.Mapper;

/**
 * AI 知识片段 Mapper
 */
@Mapper
public interface AiKnowledgeChunkMapper extends BaseMapper<AiKnowledgeChunkEntity> {
}
