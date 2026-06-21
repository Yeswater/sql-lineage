package com.wateryes.sqllineage.infrastructure.persistence.mapper;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import com.wateryes.sqllineage.infrastructure.persistence.entity.TableMetadataEntity;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;

import java.util.List;
import java.util.Optional;

/**
 * 表元数据 Mapper
 * <p>
 * 对应 lineage.table_metadata 表，支持按数据源和 schema 查询。
 *
 * @author wateryes
 */
@Mapper
public interface TableMetadataMapper extends BaseMapper<TableMetadataEntity> {

    /**
     * 按数据源 ID 查询所有表元数据
     */
    List<TableMetadataEntity> selectByDatasourceId(@Param("datasourceId") Long datasourceId);

    /**
     * 按数据源 ID 和 schema 名查询
     */
    List<TableMetadataEntity> selectByDatasourceAndSchema(
            @Param("datasourceId") Long datasourceId,
            @Param("schemaName") String schemaName);

    /**
     * 按数据源 ID、schema 名和表名精确查询
     */
    Optional<TableMetadataEntity> selectByUniqueKey(
            @Param("datasourceId") Long datasourceId,
            @Param("schemaName") String schemaName,
            @Param("tableName") String tableName);

    /**
     * 按数据源 ID 与表名精确查询（MySQL 等无 schema 场景）
     */
    Optional<TableMetadataEntity> selectByDatasourceAndTableName(
            @Param("datasourceId") Long datasourceId,
            @Param("tableName") String tableName);

    /**
     * 按表名模糊查询
     */
    List<TableMetadataEntity> selectByTableNameContaining(@Param("tableName") String tableName);

    /**
     * 按关键词搜索表元数据（表名或 schema.table）
     *
     * @param keyword 搜索关键词
     * @param limit   最大返回条数
     * @return 匹配的表元数据列表
     */
    List<TableMetadataEntity> searchByKeyword(@Param("keyword") String keyword, @Param("limit") int limit);

    /**
     * 按同步状态查询
     */
    List<TableMetadataEntity> selectBySyncStatus(@Param("syncStatus") String syncStatus);

    /**
     * 按全限定名或裸表名检查是否存在于数据源同步元数据
     *
     * @param qualifiedName 如 ods.orders 或 orders
     */
    boolean existsByQualifiedName(@Param("qualifiedName") String qualifiedName);
}
