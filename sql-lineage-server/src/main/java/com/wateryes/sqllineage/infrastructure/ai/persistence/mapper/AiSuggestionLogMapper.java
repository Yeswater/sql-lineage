package com.wateryes.sqllineage.infrastructure.ai.persistence.mapper;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import com.wateryes.sqllineage.infrastructure.ai.persistence.entity.AiSuggestionLogEntity;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;
import org.apache.ibatis.annotations.Select;

import java.util.List;

/**
 * AI 智能建模建议日志 Mapper
 *
 * @author wateryes
 */
@Mapper
public interface AiSuggestionLogMapper extends BaseMapper<AiSuggestionLogEntity> {

    /**
     * 按分析 ID 与状态查询建议日志
     *
     * @param analysisId 分析记录 ID
     * @param status     状态：PENDING / CONFIRMED / IGNORED
     * @return 匹配的日志列表
     */
    @Select("""
            SELECT * FROM ai_suggestion_log
            WHERE analysis_id = #{analysisId} AND status = #{status}
            ORDER BY gmt_create DESC
            """)
    List<AiSuggestionLogEntity> selectByAnalysisIdAndStatus(@Param("analysisId") Long analysisId,
                                                            @Param("status") String status);
}
