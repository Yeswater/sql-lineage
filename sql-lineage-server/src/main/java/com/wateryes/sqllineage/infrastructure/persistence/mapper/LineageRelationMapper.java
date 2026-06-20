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

    /**
     * 影响分析：查询指定表作为源表的所有关系（下游遍历）
     */
    List<LineageRelationEntity> selectBySourceTable(String tableName);

    /**
     * 溯源分析：查询指定表作为目标表的所有关系（上游遍历）
     */
    List<LineageRelationEntity> selectByTargetTable(String tableName);

    /**
     * 获取所有出现过的源表名（去重）
     */
    List<String> selectDistinctSourceTables();

    /**
     * 获取所有出现过的目标表名（去重）
     */
    List<String> selectDistinctTargetTables();

    /**
     * 列级血缘：查询与指定表+列相关的直接关系
     */
    List<LineageRelationEntity> selectByTableAndColumn(String tableName, String columnName);

    /**
     * 全局图谱：查询全部表级关系（源表、目标表均非空）
     */
    List<LineageRelationEntity> selectAllTableRelations();

    /**
     * 查询指定表在列级血缘中出现过的列名（去重）
     *
     * @param tableName 表名（支持 schema.table）
     * @return 列名列表
     */
    List<String> selectLineageColumnsByTable(String tableName);
}
