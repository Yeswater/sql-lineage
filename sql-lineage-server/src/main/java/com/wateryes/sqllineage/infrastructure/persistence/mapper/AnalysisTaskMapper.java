package com.wateryes.sqllineage.infrastructure.persistence.mapper;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import com.wateryes.sqllineage.infrastructure.persistence.entity.AnalysisTaskEntity;
import org.apache.ibatis.annotations.Mapper;

/**
 * 批处理任务 Mapper
 *
 * @author wateryes
 */
@Mapper
public interface AnalysisTaskMapper extends BaseMapper<AnalysisTaskEntity> {
}
