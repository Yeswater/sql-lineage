package com.wateryes.sqllineage.infrastructure.persistence.mapper;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import com.wateryes.sqllineage.infrastructure.persistence.entity.IngestedTableEntity;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;

import java.util.List;
import java.util.Optional;

/**
 * 基线元数据 Mapper
 *
 * @author wateryes
 */
@Mapper
public interface IngestedTableMapper extends BaseMapper<IngestedTableEntity> {

    /**
     * 按表名查询基线元数据
     */
    List<IngestedTableEntity> selectByTableName(@Param("tableName") String tableName);

    /**
     * 按表名模糊查询
     */
    List<IngestedTableEntity> selectByTableNameContainingIgnoreCase(@Param("keyword") String keyword);

    /**
     * 按类型查询
     */
    List<IngestedTableEntity> selectByTableType(@Param("tableType") String tableType);

    /**
     * 按表名精确查找最新一条（用于去重）
     */
    Optional<IngestedTableEntity> selectTopByTableNameOrderByUpdatedAtDesc(@Param("tableName") String tableName);

    /**
     * 检查表名是否已存在
     */
    boolean existsByTableName(@Param("tableName") String tableName);

    /**
     * 按全限定名或裸表名检查是否存在于基线元数据
     *
     * @param qualifiedName 如 ods.orders 或 orders
     */
    boolean existsByQualifiedName(@Param("qualifiedName") String qualifiedName);
}
