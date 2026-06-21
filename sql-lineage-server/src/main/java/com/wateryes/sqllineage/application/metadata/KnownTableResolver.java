package com.wateryes.sqllineage.application.metadata;

import com.wateryes.sqllineage.infrastructure.persistence.mapper.IngestedTableMapper;
import com.wateryes.sqllineage.infrastructure.persistence.mapper.TableMetadataMapper;
import org.springframework.stereotype.Service;

/**
 * 已知表判定——统一 ingested_table 与 table_metadata 两套元数据源
 */
@Service
public class KnownTableResolver {

    private final IngestedTableMapper ingestedTableMapper;
    private final TableMetadataMapper tableMetadataMapper;

    public KnownTableResolver(IngestedTableMapper ingestedTableMapper,
                              TableMetadataMapper tableMetadataMapper) {
        this.ingestedTableMapper = ingestedTableMapper;
        this.tableMetadataMapper = tableMetadataMapper;
    }

    /**
     * 判断表引用是否已在基线或数据源元数据中存在
     *
     * @param tableRef SQL 中的表引用（如 ods.orders）
     * @return true 表示已知，无需 AI 建模
     */
    public boolean isKnownTable(String tableRef) {
        if (tableRef == null || tableRef.isBlank()) {
            return false;
        }
        String trimmed = tableRef.trim();
        if (ingestedTableMapper.existsByQualifiedName(trimmed)) {
            return true;
        }
        return tableMetadataMapper.existsByQualifiedName(trimmed);
    }

    /**
     * 判定表是否仅存在于数据源同步元数据（未入 ingested_table）
     *
     * @param tableRef 表引用
     * @return true 表示仅在 table_metadata 中命中
     */
    public boolean isOnlyInDatasourceMetadata(String tableRef) {
        if (tableRef == null || tableRef.isBlank()) {
            return false;
        }
        String trimmed = tableRef.trim();
        if (ingestedTableMapper.existsByQualifiedName(trimmed)) {
            return false;
        }
        return tableMetadataMapper.existsByQualifiedName(trimmed);
    }
}
