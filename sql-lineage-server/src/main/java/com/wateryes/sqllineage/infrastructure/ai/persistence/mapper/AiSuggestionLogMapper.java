package com.wateryes.sqllineage.infrastructure.ai.persistence.mapper;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import com.wateryes.sqllineage.infrastructure.ai.persistence.entity.AiSuggestionLogEntity;
import org.apache.ibatis.annotations.Mapper;

/**
 * AI 智能建模建议日志 Mapper
 *
 * @author wateryes
 */
@Mapper
public interface AiSuggestionLogMapper extends BaseMapper<AiSuggestionLogEntity> {
}
