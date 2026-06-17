package com.wateryes.sqllineage.application.excel.port;

import com.wateryes.sqllineage.domain.excel.model.ExportTemplateConfig;

import jakarta.servlet.http.HttpServletResponse;
import java.io.OutputStream;
import java.util.List;
import java.util.Map;

public interface ExcelExportPort {

    void exportWithTemplate(List<?> data, ExportTemplateConfig config, OutputStream outputStream);

    void exportWithTemplate(List<?> data, ExportTemplateConfig config, HttpServletResponse response);

    void exportSimple(List<String> headers, List<String> fieldNames,
                      List<?> data, String sheetName, OutputStream outputStream);

    void exportSimple(List<String> headers, List<String> fieldNames,
                      List<?> data, String sheetName, HttpServletResponse response);
}
