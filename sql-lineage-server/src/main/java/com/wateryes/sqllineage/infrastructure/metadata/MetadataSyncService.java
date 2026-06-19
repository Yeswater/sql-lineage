package com.wateryes.sqllineage.infrastructure.metadata;

import com.wateryes.sqllineage.infrastructure.metadata.JdbcMetadataCollector.ColumnMeta;
import com.wateryes.sqllineage.infrastructure.metadata.JdbcMetadataCollector.TableMeta;
import com.wateryes.sqllineage.infrastructure.persistence.entity.DatasourceEntity;
import com.wateryes.sqllineage.infrastructure.persistence.entity.TableMetadataEntity;
import com.wateryes.sqllineage.infrastructure.persistence.mapper.DatasourceMapper;
import com.wateryes.sqllineage.infrastructure.persistence.mapper.TableMetadataMapper;
import com.wateryes.sqllineage.interfaces.rest.dto.DatasourceSyncResultVO;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.jdbc.datasource.DriverManagerDataSource;
import org.springframework.stereotype.Service;

import javax.sql.DataSource;
import java.time.LocalDateTime;
import java.util.Map;
import java.util.Optional;

/**
 * 数据源元数据同步服务——供定时任务与手动同步 API 复用
 */
@Service
public class MetadataSyncService {

    private static final Logger log = LoggerFactory.getLogger(MetadataSyncService.class);

    @Autowired
    private DatasourceMapper datasourceMapper;

    @Autowired
    private TableMetadataMapper tableMetadataMapper;

    @Autowired
    private JdbcMetadataCollector metadataCollector;

    @Autowired
    private SchemaChangeDetector schemaChangeDetector;

    /**
     * 按数据源 ID 同步元数据
     *
     * @param datasourceId 数据源 ID
     * @return 同步摘要
     */
    public DatasourceSyncResultVO syncById(Long datasourceId) {
        DatasourceEntity ds = datasourceMapper.selectById(datasourceId);
        if (ds == null) {
            return null;
        }
        return syncDatasource(ds);
    }

    /**
     * 同步单个数据源元数据
     *
     * @param ds 数据源实体
     * @return 同步摘要
     */
    public DatasourceSyncResultVO syncDatasource(DatasourceEntity ds) {
        long start = System.currentTimeMillis();
        log.info("手动同步数据源 [{}] (type={}, host={}:{})",
                ds.getName(), ds.getType(), ds.getHost(), ds.getPort());

        DataSource dataSource = buildDataSource(ds);
        String schemaPattern = ds.getDatabaseName() != null ? ds.getDatabaseName() : "public";
        Map<String, TableMeta> tableMetas = metadataCollector.collectTableMetadata(dataSource, schemaPattern);

        int synced = 0;
        int unchanged = 0;
        int failed = 0;

        for (TableMeta meta : tableMetas.values()) {
            try {
                if (syncTable(ds.getId(), meta)) {
                    synced++;
                } else {
                    unchanged++;
                }
            } catch (Exception e) {
                failed++;
                log.warn("同步表 [{}.{}] 失败: {}", meta.getSchema(), meta.getTableName(), e.getMessage());
            }
        }

        ds.setLastSyncAt(LocalDateTime.now());
        datasourceMapper.updateById(ds);

        long durationMs = System.currentTimeMillis() - start;
        log.info("数据源 [{}] 同步完成: 新增/更新 {} 个表, {} 个无变化, {} 个失败, 耗时 {}ms",
                ds.getName(), synced, unchanged, failed, durationMs);

        return DatasourceSyncResultVO.builder()
                .datasourceId(ds.getId())
                .datasourceName(ds.getName())
                .syncedTables(synced)
                .unchangedTables(unchanged)
                .failedTables(failed)
                .durationMs(durationMs)
                .build();
    }

    private boolean syncTable(Long datasourceId, TableMeta meta) {
        String ddlSnippet = metadataCollector.generateDdlSnippet(meta.getTableName(), meta.getColumns());
        String ddlHash = schemaChangeDetector.computeHash(ddlSnippet);
        String columnsJson = metadataCollector.toColumnsJson(meta.getColumns());

        Optional<TableMetadataEntity> existing = tableMetadataMapper.selectByUniqueKey(
                datasourceId, meta.getSchema(), meta.getTableName());

        if (existing.isPresent()) {
            TableMetadataEntity entity = existing.get();
            if (!schemaChangeDetector.hasChanged(meta.getTableName(), ddlHash, entity.getSqlHash())) {
                return false;
            }
            entity.setTableType(meta.getTableType());
            entity.setColumnsJson(columnsJson);
            entity.setDdlText(ddlSnippet);
            entity.setSqlHash(ddlHash);
            entity.setTableComment(meta.getComment());
            entity.setSyncStatus("SYNCED");
            entity.setSyncError(null);
            tableMetadataMapper.updateById(entity);
        } else {
            TableMetadataEntity entity = TableMetadataEntity.builder()
                    .datasourceId(datasourceId)
                    .schemaName(meta.getSchema())
                    .tableName(meta.getTableName())
                    .tableType(meta.getTableType())
                    .columnsJson(columnsJson)
                    .ddlText(ddlSnippet)
                    .sqlHash(ddlHash)
                    .tableComment(meta.getComment())
                    .syncStatus("SYNCED")
                    .build();
            tableMetadataMapper.insert(entity);
        }
        return true;
    }

    private DataSource buildDataSource(DatasourceEntity ds) {
        DriverManagerDataSource dataSource = new DriverManagerDataSource();
        dataSource.setUrl(buildJdbcUrl(ds));
        dataSource.setUsername(ds.getUsername());
        dataSource.setPassword(ds.getPassword());
        dataSource.setDriverClassName(determineDriverClass(ds.getType()));
        return dataSource;
    }

    private String buildJdbcUrl(DatasourceEntity ds) {
        String type = ds.getType() != null ? ds.getType().toLowerCase() : "postgresql";
        String host = ds.getHost() != null ? ds.getHost() : "localhost";
        int port = ds.getPort() != null ? ds.getPort() : 5432;
        String db = ds.getDatabaseName() != null ? ds.getDatabaseName() : "postgres";

        return switch (type) {
            case "mysql" -> String.format(
                    "jdbc:mysql://%s:%d/%s?useSSL=false&allowPublicKeyRetrieval=true&serverTimezone=UTC",
                    host, port, db);
            case "clickhouse" -> String.format("jdbc:clickhouse://%s:%d/%s", host, port, db);
            default -> String.format("jdbc:postgresql://%s:%d/%s", host, port, db);
        };
    }

    private String determineDriverClass(String type) {
        if (type == null) {
            return "org.postgresql.Driver";
        }
        return switch (type.toLowerCase()) {
            case "mysql" -> "com.mysql.cj.jdbc.Driver";
            case "clickhouse" -> "com.clickhouse.jdbc.ClickHouseDriver";
            default -> "org.postgresql.Driver";
        };
    }
}
