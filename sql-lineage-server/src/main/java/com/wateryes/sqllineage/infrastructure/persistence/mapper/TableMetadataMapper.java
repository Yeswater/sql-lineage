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
     * 按表名模糊查询
     */
    List<TableMetadataEntity> selectByTableNameContaining(@Param("tableName") String tableName);

    /**
     * 按同步状态查询
     */
    List<TableMetadataEntity> selectBySyncStatus(@Param("syncStatus") String syncStatus);
}
