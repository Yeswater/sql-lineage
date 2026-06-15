package com.wateryes.easyexcel.service;

import com.wateryes.easyexcel.model.ExcelImportResult;
import com.wateryes.easyexcel.model.ExcelParseConfig;
import com.wateryes.easyexcel.model.SqlGenerateConfig;

import java.io.InputStream;
import java.util.List;
import java.util.Map;

public interface ExcelParserService {

    List<Map<String, String>> parseExcel(InputStream inputStream, ExcelParseConfig config);

    ExcelImportResult parseAndGenerateSql(InputStream inputStream,
                                          ExcelParseConfig parseConfig,
                                          SqlGenerateConfig sqlConfig);
}
