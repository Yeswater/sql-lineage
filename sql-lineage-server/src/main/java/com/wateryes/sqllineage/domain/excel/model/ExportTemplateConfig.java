package com.wateryes.sqllineage.domain.excel.model;

import lombok.Builder;
import lombok.Data;

import java.util.List;
import java.util.Map;

@Data
@Builder
public class ExportTemplateConfig {

    private String templateFilePath;

    private String sheetName;

    private List<String> headers;

    private List<String> fieldNames;

    private boolean autoWidth;
}
