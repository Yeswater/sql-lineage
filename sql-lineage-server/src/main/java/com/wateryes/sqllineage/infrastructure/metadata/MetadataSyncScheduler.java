package com.wateryes.sqllineage.infrastructure.metadata;

import com.fasterxml.jackson.core.JsonProcessingException;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.wateryes.sqllineage.infrastructure.metadata.JdbcMetadataCollector.ColumnMeta;
import com.wateryes.sqllineage.infrastructure.metadata.JdbcMetadataCollector.TableMeta;
import com.wateryes.sqllineage.infrastructure.persistence.entity.DatasourceEntity;
import com.wateryes.sqllineage.infrastructure.persistence.entity.TableMetadataEntity;
import com.wateryes.sqllineage.infrastructure.persistence.mapper.DatasourceMapper;
import com.wateryes.sqllineage.infrastructure.persistence.mapper.TableMetadataMapper;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.jdbc.datasource.DriverManagerDataSource;
import org.springframework.scheduling.annotation.EnableScheduling;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;

import javax.sql.DataSource;
import java.time.LocalDateTime;
import java.util.List;
import java.util.Map;
import java.util.Optional;

/**
 * 元数据定时同步调度器——每天凌晨 3 点自动同步所有数据源的元数据
 * <p>
 * 遍历 {@link DatasourceEntity} 中的所有数据源，通过 JDBC 连接采集表结构，
 * 将采集结果写入 {@code table_metadata} 表，并检测 Schema 变更。
 * <p>
 * 可通过配置关闭同步：{@code metadata.sync.enabled=false}
 *
 * @author wateryes
 */
@Component
@EnableScheduling
@ConditionalOnProperty(name = "metadata.sync.enabled", havingValue = "true", matchIfMissing = true)
public class MetadataSyncScheduler {

    private static final Logger log = LoggerFactory.getLogger(MetadataSyncScheduler.class);

    @Autowired
    private DatasourceMapper datasourceMapper;

    @Autowired
    private TableMetadataMapper tableMetadataMapper;

    @Autowired
    private JdbcMetadataCollector metadataCollector;

    @Autowired
    private SchemaChangeDetector schemaChangeDetector;

    @Autowired
    private ObjectMapper objectMapper;

    /**
     * 每天凌晨 3 点执行全量同步
     */
    @Scheduled(cron = "0 0 3 * * ?")
    public void syncAllDatasources() {
        log.info("开始定时同步所有数据源元数据...");

        List<DatasourceEntity> datasources = datasourceMapper.selectList(null);
        if (datasources.isEmpty()) {
            log.info("没有已配置的数据源，跳过定时同步");
            return;
        }

        for (DatasourceEntity ds : datasources) {
            try {
                syncSingleDatasource(ds);
            } catch (Exception e) {
                log.error("数据源 [{}] 同步失败: {}", ds.getName(), e.getMessage(), e);
            }
        }

        log.info("定时同步完成: 共处理 {} 个数据源", datasources.size());
    }

    /**
     * 同步单个数据源的元数据
     */
    private void syncSingleDatasource(DatasourceEntity ds) {
        log.info("同步数据源 [{}] (type={}, host={}:{})",
                ds.getName(), ds.getType(), ds.getHost(), ds.getPort());

        // 1. 构建 JDBC DataSource
        DataSource dataSource = buildDataSource(ds);

        // 2. 采集元数据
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

        // 3. 更新数据源同步时间
        ds.setLastSyncAt(LocalDateTime.now());
        datasourceMapper.updateById(ds);

        log.info("数据源 [{}] 同步完成: 新增/更新 {} 个表, {} 个无变化, {} 个失败",
                ds.getName(), synced, unchanged, failed);
    }

    /**
     * 同步单个表元数据
     *
     * @param datasourceId 数据源 ID
     * @param meta         采集到的表元数据
     * @return true 如果发生了更新
     */
    private boolean syncTable(Long datasourceId, TableMeta meta) {
        String columnsJson = metadataCollector.toColumnsJson(meta.getColumns());
        String ddlSnippet = metadataCollector.generateDdlSnippet(meta.getTableName(), meta.getColumns());
        String ddlHash = schemaChangeDetector.computeHash(ddlSnippet);

        // 查询数据库中是否已有该表的元数据
        Optional<TableMetadataEntity> existing = tableMetadataMapper.selectByUniqueKey(
                datasourceId, meta.getSchema(), meta.getTableName());

        if (existing.isPresent()) {
            TableMetadataEntity entity = existing.get();

            // 检测变更
            if (!schemaChangeDetector.hasChanged(meta.getTableName(), ddlHash, entity.getSqlHash())) {
                return false;
            }

            // 更新记录
            entity.setTableType(meta.getTableType());
            entity.setColumnsJson(columnsJson);
            entity.setDdlText(ddlSnippet);
            entity.setSqlHash(ddlHash);
            entity.setTableComment(meta.getComment());
            entity.setSyncStatus("SYNCED");
            entity.setSyncError(null);
            tableMetadataMapper.updateById(entity);

            log.debug("更新表元数据: {}.{}", meta.getSchema(), meta.getTableName());
        } else {
            // 新增记录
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

            log.debug("新增表元数据: {}.{}", meta.getSchema(), meta.getTableName());
        }

        return true;
    }

    /**
     * 根据 DatasourceEntity 构建 JDBC DataSource
     */
    private DataSource buildDataSource(DatasourceEntity ds) {
        String jdbcUrl = buildJdbcUrl(ds);
        DriverManagerDataSource dataSource = new DriverManagerDataSource();
        dataSource.setUrl(jdbcUrl);
        dataSource.setUsername(ds.getUsername());
        dataSource.setPassword(ds.getPassword());
        dataSource.setDriverClassName(determineDriverClass(ds.getType()));
        return dataSource;
    }

    /**
     * 根据数据源类型构建 JDBC URL
     */
    private String buildJdbcUrl(DatasourceEntity ds) {
        String type = ds.getType() != null ? ds.getType().toLowerCase() : "postgresql";
        String host = ds.getHost() != null ? ds.getHost() : "localhost";
        int port = ds.getPort() != null ? ds.getPort() : 5432;
        String db = ds.getDatabaseName() != null ? ds.getDatabaseName() : "postgres";

        return switch (type) {
            case "mysql" -> String.format("jdbc:mysql://%s:%d/%s?useSSL=false&allowPublicKeyRetrieval=true&serverTimezone=UTC", host, port, db);
            case "clickhouse" -> String.format("jdbc:clickhouse://%s:%d/%s", host, port, db);
            default -> String.format("jdbc:postgresql://%s:%d/%s", host, port, db);
        };
    }

    /**
     * 确定 JDBC 驱动类
     */
    private String determineDriverClass(String type) {
        if (type == null) return "org.postgresql.Driver";
        return switch (type.toLowerCase()) {
            case "mysql" -> "com.mysql.cj.jdbc.Driver";
            case "clickhouse" -> "com.clickhouse.jdbc.ClickHouseDriver";
            default -> "org.postgresql.Driver";
        };
    }
}
