package com.wateryes.sqllineage.infrastructure.excel;

import com.alibaba.excel.EasyExcel;
import com.alibaba.excel.ExcelWriter;
import com.alibaba.excel.write.builder.ExcelWriterBuilder;
import com.alibaba.excel.write.builder.ExcelWriterSheetBuilder;
import com.alibaba.excel.write.metadata.WriteSheet;
import com.alibaba.excel.write.metadata.fill.FillConfig;
import com.wateryes.sqllineage.domain.excel.model.ExportTemplateConfig;
import com.wateryes.sqllineage.application.excel.port.ExcelExportPort;
import jakarta.servlet.http.HttpServletResponse;
import org.springframework.stereotype.Service;

import java.io.IOException;
import java.io.OutputStream;
import java.net.URLEncoder;
import java.nio.charset.StandardCharsets;
import java.util.HashSet;
import java.util.List;

@Service
public class EasyExcelExportAdapter implements ExcelExportPort {

    @Override
    public void exportWithTemplate(List<?> data, ExportTemplateConfig config, OutputStream outputStream) {
        if (config.getTemplateFilePath() != null && !config.getTemplateFilePath().isEmpty()) {
            try (ExcelWriter excelWriter = EasyExcel.write(outputStream)
                    .withTemplate(config.getTemplateFilePath())
                    .build()) {
                WriteSheet writeSheet = EasyExcel.writerSheet(config.getSheetName()).build();
                FillConfig fillConfig = FillConfig.builder().forceNewRow(Boolean.TRUE).build();
                excelWriter.fill(data, fillConfig, writeSheet);
            }
        } else {
            exportSimple(config.getHeaders(), config.getFieldNames(), data, config.getSheetName(), outputStream);
        }
    }

    @Override
    public void exportWithTemplate(List<?> data, ExportTemplateConfig config, HttpServletResponse response) {
        setResponseHeaders(response, config.getSheetName() != null ? config.getSheetName() : "export.xlsx");
        try {
            exportWithTemplate(data, config, response.getOutputStream());
        } catch (IOException e) {
            throw new RuntimeException("导出失败", e);
        }
    }

    @Override
    public void exportSimple(List<String> headers, List<String> fieldNames,
                             List<?> data, String sheetName, OutputStream outputStream) {
        ExcelWriterBuilder writerBuilder = EasyExcel.write(outputStream);
        if (headers != null && !headers.isEmpty()) {
            writerBuilder.head(getHeadList(headers));
        }
        ExcelWriterSheetBuilder sheetBuilder = writerBuilder.sheet(
                sheetName != null ? sheetName : "Sheet1");
        if (fieldNames != null && !fieldNames.isEmpty()) {
            sheetBuilder.includeColumnFieldNames(new HashSet<>(fieldNames));
        }
        sheetBuilder.doWrite(data);
    }

    @Override
    public void exportSimple(List<String> headers, List<String> fieldNames,
                             List<?> data, String sheetName, HttpServletResponse response) {
        String fileName = (sheetName != null ? sheetName : "export") + ".xlsx";
        setResponseHeaders(response, fileName);
        try {
            exportSimple(headers, fieldNames, data, sheetName, response.getOutputStream());
        } catch (IOException e) {
            throw new RuntimeException("导出失败", e);
        }
    }

    private List<List<String>> getHeadList(List<String> headers) {
        return headers.stream()
                .map(h -> List.of(h))
                .toList();
    }

    private void setResponseHeaders(HttpServletResponse response, String fileName) {
        response.setContentType("application/vnd.openxmlformats-officedocument.spreadsheetml.sheet");
        response.setCharacterEncoding("utf-8");
        String encodedFileName = URLEncoder.encode(fileName, StandardCharsets.UTF_8)
                .replace("+", "%20");
        response.setHeader("Content-disposition", "attachment;filename*=utf-8''" + encodedFileName);
    }
}
