package com.wateryes.sqllineage.application.integration;

import com.wateryes.sqllineage.application.excel.port.ExcelParserPort;
import com.wateryes.sqllineage.domain.excel.model.ExcelParseConfig;
import com.wateryes.sqllineage.infrastructure.persistence.entity.LineageAnalysisEntity;
import com.wateryes.sqllineage.infrastructure.persistence.entity.LineageRelationEntity;
import com.wateryes.sqllineage.infrastructure.persistence.entity.LineageTableNodeEntity;
import com.wateryes.sqllineage.infrastructure.persistence.mapper.LineageAnalysisMapper;
import com.wateryes.sqllineage.infrastructure.persistence.mapper.LineageRelationMapper;
import com.wateryes.sqllineage.infrastructure.persistence.mapper.LineageTableNodeMapper;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.io.InputStream;
import java.util.*;

/**
 * 数据库导入服务——从 Excel 批量导入 SQL 血缘数据到数据库
 *
 * @author wateryes
 */
@Service
public class DatabaseImportUseCase {

    private static final Logger log = LoggerFactory.getLogger(DatabaseImportUseCase.class);

    @Autowired
    private ExcelParserPort excelParserService;

    @Autowired
    private LineageAnalysisMapper analysisMapper;

    @Autowired
    private LineageTableNodeMapper tableNodeMapper;

    @Autowired
    private LineageRelationMapper relationMapper;

    /**
     * 从 Excel 输入流批量导入血缘数据
     *
     * @param inputStream Excel 文件流
     * @param sheetName   Sheet 名称
     * @return 导入结果统计
     */
    @Transactional
    public ImportResult importFromExcel(InputStream inputStream, String sheetName) {
        Map<String, String> columnMapping = Map.of(
                "sql_id", "sql_id",
                "category", "category",
                "sql_text", "sql_text",
                "description", "description",
                "tables_referenced", "tables_referenced",
                "tables_affected", "tables_affected"
        );

        ExcelParseConfig parseConfig = ExcelParseConfig.builder()
                .sheetName(sheetName != null && !sheetName.isBlank() ? sheetName : "financial_sql_test")
                .columnMapping(columnMapping)
                .hasHeader(true)
                .headerRowNumber(1)
                .streaming(false)
                .build();

        List<Map<String, String>> records = excelParserService.parseExcel(inputStream, parseConfig);
        log.info("共解析 {} 条 SQL 记录", records.size());

        int total = records.size();
        int succeeded = 0;
        int failed = 0;

        for (int i = 0; i < records.size(); i++) {
            try {
                saveRecord(records.get(i));
                succeeded++;
            } catch (Exception e) {
                failed++;
                log.error("导入记录失败: sql_id={}, error={}", records.get(i).get("sql_id"), e.getMessage());
            }
        }

        log.info("导入完成！成功 {} 条，失败 {} 条", succeeded, failed);
        return new ImportResult(total, succeeded, failed);
    }

    @Transactional
    protected void saveRecord(Map<String, String> rec) {
        String sqlText = rec.get("sql_text");
        if (sqlText == null || sqlText.isBlank()) return;

        LineageAnalysisEntity analysis = LineageAnalysisEntity.builder()
                .originalSql(sqlText)
                .summary(rec.getOrDefault("description", ""))
                .rawResponse(null)
                .build();
        analysisMapper.insert(analysis);
        Long analysisId = analysis.getId();

        String tablesRef = rec.get("tables_referenced");
        if (tablesRef != null && !tablesRef.isBlank()) {
            List<String> sources = Arrays.stream(tablesRef.split(","))
                    .map(String::trim).filter(s -> !s.isEmpty()).toList();
            for (String tbl : sources) {
                LineageTableNodeEntity entity = LineageTableNodeEntity.builder()
                        .analysisId(analysisId).tableName(tbl).nodeType("source").build();
                tableNodeMapper.insert(entity);
            }
        }

        String tablesAff = rec.get("tables_affected");
        if (tablesAff != null && !tablesAff.isBlank()) {
            List<String> targets = Arrays.stream(tablesAff.split(","))
                    .map(String::trim).filter(s -> !s.isEmpty()).toList();
            for (String tbl : targets) {
                LineageTableNodeEntity entity = LineageTableNodeEntity.builder()
                        .analysisId(analysisId).tableName(tbl).nodeType("target").build();
                tableNodeMapper.insert(entity);
            }
        }

        if (tablesRef != null && !tablesRef.isBlank() && tablesAff != null && !tablesAff.isBlank()) {
            List<String> sources = Arrays.stream(tablesRef.split(","))
                    .map(String::trim).filter(s -> !s.isEmpty()).toList();
            List<String> targets = Arrays.stream(tablesAff.split(","))
                    .map(String::trim).filter(s -> !s.isEmpty()).toList();
            for (String src : sources) {
                for (String tgt : targets) {
                    LineageRelationEntity entity = LineageRelationEntity.builder()
                            .analysisId(analysisId).sourceTable(src)
                            .targetTable(tgt).relationType("reference").build();
                    relationMapper.insert(entity);
                }
            }
        }
    }

    /**
     * 导入结果
     */
    public record ImportResult(int total, int succeeded, int failed) {
    }
}
