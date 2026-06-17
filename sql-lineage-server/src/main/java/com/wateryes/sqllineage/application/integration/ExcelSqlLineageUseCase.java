package com.wateryes.sqllineage.application.integration;

import com.wateryes.sqllineage.application.integration.model.IntegrationRequest;
import com.wateryes.sqllineage.application.integration.model.IntegrationResult;
import org.springframework.web.multipart.MultipartFile;

public interface ExcelSqlLineageUseCase {

    IntegrationResult processExcelFile(MultipartFile file, IntegrationRequest request);

    IntegrationResult processSqlText(String sqlText);
}
