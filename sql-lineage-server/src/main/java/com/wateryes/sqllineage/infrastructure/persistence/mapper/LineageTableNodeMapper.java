package com.wateryes.sqllineage.infrastructure.persistence.mapper;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import com.wateryes.sqllineage.infrastructure.persistence.entity.LineageTableNodeEntity;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;

import java.util.List;
import java.util.Optional;

/**
 * 表节点 Mapper
 *
 * @author wateryes
 */
@Mapper
public interface LineageTableNodeMapper extends BaseMapper<LineageTableNodeEntity> {

    /**
     * 按分析记录 ID 查询节点列表
     */
    List<LineageTableNodeEntity> selectByAnalysisId(Long analysisId);

    /**
     * 按分析记录 ID 删除节点
     */
    int deleteByAnalysisId(Long analysisId);

    /**
     * 按表名查询所有历史节点（用于跨分析上下文注入）
     */
    List<LineageTableNodeEntity> selectByTableName(String tableName);

    /**
     * 查询某个表的最新节点记录
     */
    Optional<LineageTableNodeEntity> selectTopByTableNameOrderByCreatedAtDesc(String tableName);

    /**
     * 按关键词模糊查询去重表名
     *
     * @param keyword 搜索关键词
     * @param limit   最大返回条数
     * @return 去重后的表名列表
     */
    List<String> selectDistinctTableNamesContaining(@Param("keyword") String keyword, @Param("limit") int limit);
}
