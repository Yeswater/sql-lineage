package com.wateryes.easyexcel.model;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.util.List;
import java.util.Map;

@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class ExcelImportResult {

    private long totalRows;

    private List<Map<String, String>> records;

    private List<String> sqlStatements;

    private List<String> errors;
}
