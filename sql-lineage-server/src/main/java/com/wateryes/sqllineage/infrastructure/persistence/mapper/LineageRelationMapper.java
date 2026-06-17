package com.wateryes.sqllineage.infrastructure.persistence.mapper;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import com.wateryes.sqllineage.infrastructure.persistence.entity.LineageRelationEntity;
import org.apache.ibatis.annotations.Mapper;

import java.util.List;

/**
 * 字段关系 Mapper
 *
 * @author wateryes
 */
@Mapper
public interface LineageRelationMapper extends BaseMapper<LineageRelationEntity> {

    /**
     * 按分析记录 ID 查询关系列表
     */
    List<LineageRelationEntity> selectByAnalysisId(Long analysisId);

    /**
     * 按分析记录 ID 删除关系
     */
    int deleteByAnalysisId(Long analysisId);
}
