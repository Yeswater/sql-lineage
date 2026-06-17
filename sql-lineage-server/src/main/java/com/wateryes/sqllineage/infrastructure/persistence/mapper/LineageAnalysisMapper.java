package com.wateryes.sqllineage.infrastructure.persistence.mapper;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import com.baomidou.mybatisplus.core.metadata.IPage;
import com.wateryes.sqllineage.infrastructure.persistence.entity.LineageAnalysisEntity;
import org.apache.ibatis.annotations.Mapper;

import java.util.List;

/**
 * 分析记录 Mapper
 *
 * @author wateryes
 */
@Mapper
public interface LineageAnalysisMapper extends BaseMapper<LineageAnalysisEntity> {

    /**
     * 分页查询所有分析记录，按创建时间倒序
     */
    IPage<LineageAnalysisEntity> selectPageByOrderByCreatedAtDesc(IPage<?> page);

    /**
     * 全量查询（历史兼容，前端已改用分页）
     */
    List<LineageAnalysisEntity> selectListByOrderByCreatedAtDesc();
}
