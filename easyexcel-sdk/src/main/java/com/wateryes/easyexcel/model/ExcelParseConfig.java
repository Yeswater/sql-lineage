package com.wateryes.easyexcel.model;

import lombok.Builder;
import lombok.Data;

import java.util.Map;

@Data
@Builder
public class ExcelParseConfig {

    private String sheetName;

    private Integer sheetIndex;

    private Map<String, String> columnMapping;

    private boolean hasHeader;

    @Builder.Default
    private Integer headerRowNumber = 1;

    @Builder.Default
    private Integer batchSize = 1000;

    public String getEffectiveSheetName() {
        return sheetName;
    }

    public Integer getEffectiveSheetIndex() {
        return sheetIndex;
    }
}
