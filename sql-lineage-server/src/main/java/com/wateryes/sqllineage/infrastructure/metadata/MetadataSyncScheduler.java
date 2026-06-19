package com.wateryes.sqllineage.infrastructure.metadata;

import com.wateryes.sqllineage.infrastructure.persistence.entity.DatasourceEntity;
import com.wateryes.sqllineage.infrastructure.persistence.mapper.DatasourceMapper;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.scheduling.annotation.EnableScheduling;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;

import java.util.List;

/**
 * 元数据定时同步调度器——每天凌晨 3 点自动同步所有数据源的元数据
 */
@Component
@EnableScheduling
@ConditionalOnProperty(name = "metadata.sync.enabled", havingValue = "true", matchIfMissing = true)
public class MetadataSyncScheduler {

    private static final Logger log = LoggerFactory.getLogger(MetadataSyncScheduler.class);

    @Autowired
    private DatasourceMapper datasourceMapper;

    @Autowired
    private MetadataSyncService metadataSyncService;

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
                metadataSyncService.syncDatasource(ds);
            } catch (Exception e) {
                log.error("数据源 [{}] 同步失败: {}", ds.getName(), e.getMessage(), e);
            }
        }

        log.info("定时同步完成: 共处理 {} 个数据源", datasources.size());
    }
}
