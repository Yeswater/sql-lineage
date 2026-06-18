package com.wateryes.sqllineage.domain.lineage.model;

import java.util.List;
import java.util.Map;

/**
 * Schema 提供者 - 根据表名查询列元数据，用于 SELECT * 展开和同名列消歧
 */
public interface SchemaProvider {

    /**
     * 获取指定表的列信息
     *
     * @param tableName 表名（支持 schema.table 格式）
     * @return 列信息列表，表不存在时返回空列表
     */
    List<ColumnInfo> getColumns(String tableName);

    /**
     * 批量获取多表的 schema（表名 → 列列表）
     *
     * @param tableNames 表名列表
     * @return 表名到列信息列表的映射，不存在的表不在 Map 中
     */
    Map<String, List<ColumnInfo>> getSchemas(List<String> tableNames);
}
