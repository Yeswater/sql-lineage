package com.wateryes.sqllineage.application.integration;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.wateryes.sqllineage.application.excel.port.ExcelParserPort;
import com.wateryes.sqllineage.domain.excel.model.ExcelParseConfig;
import com.wateryes.sqllineage.infrastructure.persistence.entity.LineageAnalysisEntity;
import com.wateryes.sqllineage.infrastructure.persistence.entity.LineageRelationEntity;
import com.wateryes.sqllineage.infrastructure.persistence.entity.LineageTableNodeEntity;
import com.wateryes.sqllineage.infrastructure.persistence.mapper.LineageAnalysisMapper;
import com.wateryes.sqllineage.infrastructure.persistence.mapper.LineageRelationMapper;
import com.wateryes.sqllineage.infrastructure.persistence.mapper.LineageTableNodeMapper;
import com.wateryes.sqllineage.infrastructure.util.SqlNormalizer;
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
        int skipped = 0;

        for (int i = 0; i < records.size(); i++) {
            try {
                if (saveRecord(records.get(i))) {
                    succeeded++;
                } else {
                    skipped++;
                }
            } catch (Exception e) {
                failed++;
                log.error("导入记录失败: sql_id={}, error={}", records.get(i).get("sql_id"), e.getMessage());
            }
        }

        log.info("导入完成！成功 {} 条，跳过 {} 条（已去重），失败 {} 条", succeeded, skipped, failed);
        return new ImportResult(total, succeeded, failed, skipped);
    }

    @Transactional
    protected boolean saveRecord(Map<String, String> rec) {
        String sqlText = rec.get("sql_text");
        if (sqlText == null || sqlText.isBlank()) return false;

        // 通过 SqlNormalizer 计算规范化 MD5，基于相同 SQL 内容去重
        String sqlMd5 = SqlNormalizer.md5(sqlText);
        if (analysisMapper.selectCount(
                new LambdaQueryWrapper<LineageAnalysisEntity>()
                        .eq(LineageAnalysisEntity::getSqlMd5, sqlMd5)
        ) > 0) {
            log.debug("SQL 已存在（基于规范化 MD5 去重），跳过保存，md5={}", sqlMd5);
            return false;
        }

        LineageAnalysisEntity analysis = LineageAnalysisEntity.builder()
                .originalSql(sqlText)
                .summary(rec.getOrDefault("description", ""))
                .rawResponse(null)
                .sqlMd5(sqlMd5)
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
        return true;
    }

    /**
     * 导入结果
     *
     * @param total     总记录数
     * @param succeeded 成功导入数
     * @param failed    失败数
     * @param skipped   跳过数（基于 SQL 规范化 MD5 去重）
     */
    public record ImportResult(int total, int succeeded, int failed, int skipped) {
    }
}
