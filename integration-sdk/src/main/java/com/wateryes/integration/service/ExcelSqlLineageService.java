package com.wateryes.integration.service;

import com.wateryes.integration.model.IntegrationRequest;
import com.wateryes.integration.model.IntegrationResult;
import org.springframework.web.multipart.MultipartFile;

public interface ExcelSqlLineageService {

    IntegrationResult processExcelFile(MultipartFile file, IntegrationRequest request);

    IntegrationResult processSqlText(String sqlText);
}
