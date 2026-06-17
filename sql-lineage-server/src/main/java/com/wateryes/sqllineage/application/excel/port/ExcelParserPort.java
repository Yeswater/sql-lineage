package com.wateryes.sqllineage.application.excel.port;

import com.wateryes.sqllineage.domain.excel.model.ExcelImportResult;
import com.wateryes.sqllineage.domain.excel.model.ExcelParseConfig;
import com.wateryes.sqllineage.domain.excel.model.SqlGenerateConfig;

import java.io.InputStream;
import java.util.List;
import java.util.Map;

/**
 * Excel 解析服务接口
 * <p>
 * 支持列名映射和注解驱动（{@link com.wateryes.sqllineage.domain.excel.annotation.ExcelColumn}）两种模式。
 *
 * @author wateryes
 */
public interface ExcelParserPort {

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
