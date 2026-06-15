package com.wateryes.sqllineage.service;

import com.wateryes.sqllineage.model.SqlLineageRequest;
import com.wateryes.sqllineage.model.SqlLineageResult;

public interface SqlLineageService {

    SqlLineageResult analyzeLineage(SqlLineageRequest request);

    SqlLineageResult analyzeLineage(String sqlText);
}
