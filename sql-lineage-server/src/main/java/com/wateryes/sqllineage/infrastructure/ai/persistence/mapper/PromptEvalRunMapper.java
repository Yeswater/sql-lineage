package com.wateryes.sqllineage.infrastructure.ai.persistence.mapper;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import com.wateryes.sqllineage.infrastructure.ai.persistence.entity.PromptEvalRunEntity;
import org.apache.ibatis.annotations.Mapper;

/**
 * Prompt 评测运行记录 Mapper
 */
@Mapper
public interface PromptEvalRunMapper extends BaseMapper<PromptEvalRunEntity> {
}
