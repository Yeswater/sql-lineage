package com.wateryes.easyexcel.service;

import com.wateryes.easyexcel.model.ExcelImportResult;
import com.wateryes.easyexcel.model.ExcelParseConfig;
import com.wateryes.easyexcel.model.SqlGenerateConfig;

import java.io.InputStream;
import java.util.List;
import java.util.Map;

/**
 * Excel 解析服务接口
 * <p>
 * 支持列名映射和注解驱动（{@link com.wateryes.easyexcel.annotation.ExcelColumn}）两种模式。
 *
 * @author wateryes
 */
public interface ExcelParserService {

    /**
     * 解析 Excel 为 Map 列表
     */
    List<Map<String, String>> parseExcel(InputStream inputStream, ExcelParseConfig config);

    /**
     * 解析 Excel 并生成 SQL
     */
    ExcelImportResult parseAndGenerateSql(InputStream inputStream,
                                          ExcelParseConfig parseConfig,
                                          SqlGenerateConfig sqlConfig);
}
