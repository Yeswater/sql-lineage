package com.wateryes.sqllineage.application.datasource;

import com.wateryes.sqllineage.domain.shared.BizCode;
import com.wateryes.sqllineage.domain.shared.BusinessException;
import com.wateryes.sqllineage.infrastructure.metadata.MetadataSyncService;
import com.wateryes.sqllineage.interfaces.rest.dto.DatasourceSyncResultVO;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Service;

/**
 * 数据源元数据同步用例
 */
@Service
public class DatasourceMetadataSyncUseCase {

    @Autowired
    private MetadataSyncService metadataSyncService;

    /**
     * 手动触发指定数据源的元数据同步
     *
     * @param datasourceId 数据源 ID
     * @return 同步摘要
     */
    public DatasourceSyncResultVO syncMetadata(Long datasourceId) {
        DatasourceSyncResultVO result = metadataSyncService.syncById(datasourceId);
        if (result == null) {
            throw new BusinessException(BizCode.NOT_FOUND, "数据源不存在: " + datasourceId);
        }
        return result;
    }
}
