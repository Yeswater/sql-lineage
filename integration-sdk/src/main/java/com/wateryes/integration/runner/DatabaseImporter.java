package com.wateryes.integration.runner;

import com.wateryes.easyexcel.model.ExcelParseConfig;
import com.wateryes.easyexcel.service.ExcelParserService;
import com.wateryes.sqllineage.entity.LineageAnalysis;
import com.wateryes.sqllineage.entity.LineageRelationEntity;
import com.wateryes.sqllineage.entity.LineageTableNodeEntity;
import com.wateryes.sqllineage.repository.LineageAnalysisRepository;
import com.wateryes.sqllineage.repository.LineageRelationRepository;
import com.wateryes.sqllineage.repository.LineageTableNodeRepository;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.CommandLineRunner;
import org.springframework.context.annotation.Profile;
import org.springframework.core.io.FileSystemResource;
import org.springframework.stereotype.Component;

import java.io.InputStream;
import java.util.*;

@Profile("import")
@Component
public class DatabaseImporter implements CommandLineRunner {

    private static final Logger log = LoggerFactory.getLogger(DatabaseImporter.class);

    @Autowired
    private ExcelParserService excelParserService;

    @Autowired(required = false)
    private LineageAnalysisRepository analysisRepository;

    @Autowired(required = false)
    private LineageTableNodeRepository tableNodeRepository;

    @Autowired(required = false)
    private LineageRelationRepository relationRepository;

    @Override
    public void run(String... args) throws Exception {
        String sourceExcelPath = "/Users/wateryes/Documents/plugin-easyexcel/integration-sdk/src/test/resources/financial_sql_test.xlsx";
        String outputExcelPath = "/Users/wateryes/Documents/plugin-easyexcel/integration-sdk/target/test-classes/pipeline_output.xlsx";

        if (analysisRepository == null) {
            log.warn("LineageAnalysisRepository 未注入，跳过导入");
            return;
        }

        log.info("开始从 {} 导入血缘数据到数据库...", sourceExcelPath);

        Map<String, String> columnMapping = Map.of(
                "sql_id", "sql_id",
                "category", "category",
                "sql_text", "sql_text",
                "description", "description",
                "tables_referenced", "tables_referenced",
                "tables_affected", "tables_affected"
        );

        ExcelParseConfig parseConfig = ExcelParseConfig.builder()
                .sheetName("financial_sql_test")
                .columnMapping(columnMapping)
                .hasHeader(true)
                .headerRowNumber(1)
                .build();

        List<Map<String, String>> records;
        try (InputStream is = new FileSystemResource(sourceExcelPath).getInputStream()) {
            records = excelParserService.parseExcel(is, parseConfig);
        }

        log.info("共解析 {} 条 SQL 记录", records.size());

        int saved = 0;
        for (Map<String, String> rec : records) {
            try {
                saveRecord(rec);
                saved++;
                if (saved % 20 == 0) {
                    log.info("已导入 {}/{}", saved, records.size());
                }
            } catch (Exception e) {
                log.error("导入记录失败: sql_id={}, error={}", rec.get("sql_id"), e.getMessage());
            }
        }

        log.info("导入完成！成功导入 {} 条记录到数据库", saved);
        log.info("可通过 GET /api/sqllineage/analyses 查询已导入的数据");
    }

    private void saveRecord(Map<String, String> rec) {
        String sqlText = rec.get("sql_text");
        if (sqlText == null || sqlText.isBlank()) return;

        LineageAnalysis analysis = LineageAnalysis.builder()
                .originalSql(sqlText)
                .summary(rec.getOrDefault("description", ""))
                .rawResponse(null)
                .build();
        analysis = analysisRepository.save(analysis);
        Long analysisId = analysis.getId();

        String tablesRef = rec.get("tables_referenced");
        if (tablesRef != null && !tablesRef.isBlank()) {
            for (String tbl : tablesRef.split(",")) {
                tbl = tbl.trim();
                if (!tbl.isEmpty()) {
                    tableNodeRepository.save(LineageTableNodeEntity.builder()
                            .analysisId(analysisId).tableName(tbl).nodeType("source").build());
                }
            }
        }

        String tablesAff = rec.get("tables_affected");
        if (tablesAff != null && !tablesAff.isBlank()) {
            for (String tbl : tablesAff.split(",")) {
                tbl = tbl.trim();
                if (!tbl.isEmpty()) {
                    tableNodeRepository.save(LineageTableNodeEntity.builder()
                            .analysisId(analysisId).tableName(tbl).nodeType("target").build());
                }
            }
        }

        if (tablesRef != null && !tablesRef.isBlank() && tablesAff != null && !tablesAff.isBlank()) {
            List<String> sources = Arrays.stream(tablesRef.split(","))
                    .map(String::trim).filter(s -> !s.isEmpty()).toList();
            List<String> targets = Arrays.stream(tablesAff.split(","))
                    .map(String::trim).filter(s -> !s.isEmpty()).toList();
            for (String src : sources) {
                for (String tgt : targets) {
                    relationRepository.save(LineageRelationEntity.builder()
                            .analysisId(analysisId).sourceTable(src)
                            .targetTable(tgt).relationType("reference").build());
                }
            }
        }
    }
}
