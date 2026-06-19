package com.wateryes.sqllineage.infrastructure.ai.persistence.mapper;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import com.wateryes.sqllineage.infrastructure.ai.persistence.entity.AutoFixLogEntity;
import org.apache.ibatis.annotations.Mapper;

/**
 * AI 自动修复建议日志 Mapper
 *
 * @author wateryes
 */
@Mapper
public interface AutoFixLogMapper extends BaseMapper<AutoFixLogEntity> {
}
