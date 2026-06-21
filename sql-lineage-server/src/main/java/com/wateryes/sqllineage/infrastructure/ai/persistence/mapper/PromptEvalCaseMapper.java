package com.wateryes.sqllineage.infrastructure.ai.persistence.mapper;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import com.wateryes.sqllineage.infrastructure.ai.persistence.entity.PromptEvalCaseEntity;
import org.apache.ibatis.annotations.Mapper;

/**
 * Prompt 评测用例 Mapper
 */
@Mapper
public interface PromptEvalCaseMapper extends BaseMapper<PromptEvalCaseEntity> {
}
