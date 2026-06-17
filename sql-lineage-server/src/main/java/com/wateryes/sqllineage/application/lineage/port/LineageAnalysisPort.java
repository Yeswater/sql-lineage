package com.wateryes.sqllineage.application.lineage.port;

import com.wateryes.sqllineage.domain.lineage.model.SqlLineageRequest;
import com.wateryes.sqllineage.domain.lineage.model.SqlLineageResult;

public interface LineageAnalysisPort {

    SqlLineageResult analyzeLineage(SqlLineageRequest request);

    SqlLineageResult analyzeLineage(String sqlText);
}
