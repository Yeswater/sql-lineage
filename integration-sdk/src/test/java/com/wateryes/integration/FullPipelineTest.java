package com.wateryes.integration;

import com.alibaba.excel.EasyExcel;
import com.wateryes.easyexcel.model.ExcelImportResult;
import com.wateryes.easyexcel.model.ExcelParseConfig;
import com.wateryes.easyexcel.model.SqlGenerateConfig;
import com.wateryes.easyexcel.service.ExcelParserService;
import com.wateryes.sqllineage.model.SqlLineageResult;
import com.wateryes.sqllineage.service.SqlLineageService;
import org.junit.jupiter.api.*;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.core.io.ClassPathResource;

import java.io.*;
import java.util.*;
import java.util.stream.Collectors;

import static org.junit.jupiter.api.Assertions.*;

@SpringBootTest(classes = IntegrationSdkApplication.class)
@TestMethodOrder(MethodOrderer.OrderAnnotation.class)
class FullPipelineTest {

    private static final Logger log = LoggerFactory.getLogger(FullPipelineTest.class);

    @Autowired(required = false)
    private ExcelParserService excelParserService;

    @Autowired(required = false)
    private SqlLineageService sqlLineageService;

    private static File testExcelFile;
    private static File outputExcelFile;
    private static int totalSqlStatements;
    private static int totalSqlLines;
    private static List<Map<String, String>> parsedRecords;

    @BeforeAll
    static void setup() throws IOException {
        ClassPathResource resource = new ClassPathResource("financial_sql_test.xlsx");
        testExcelFile = resource.getFile();
        outputExcelFile = new File(testExcelFile.getParent(), "pipeline_output.xlsx");
        log.info("测试数据文件: {}", testExcelFile.getAbsolutePath());
        log.info("输出文件路径: {}", outputExcelFile.getAbsolutePath());
    }

    @Test
    @Order(1)
    @DisplayName("Step 1: 导入 Excel — 解析 100 条金融 SQL")
    void testExcelImport() {
        assertNotNull(excelParserService, "ExcelParserService 注入失败");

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

        try (FileInputStream fis = new FileInputStream(testExcelFile)) {
            SqlGenerateConfig sqlConfig = SqlGenerateConfig.builder()
                    .tableName("financial_sql")
                    .build();

            ExcelImportResult result = excelParserService.parseAndGenerateSql(fis, parseConfig, sqlConfig);
            parsedRecords = result.getRecords();

            assertNotNull(parsedRecords, "解析结果不应为 null");
            assertEquals(100, parsedRecords.size(),
                    "应解析出 100 条记录, 实际: " + parsedRecords.size());

            totalSqlStatements = parsedRecords.size();
            totalSqlLines = parsedRecords.stream()
                    .mapToInt(r -> r.getOrDefault("sql_text", "").split("\n").length)
                    .sum();

            long nonEmptySql = parsedRecords.stream()
                    .filter(r -> r.get("sql_text") != null && !r.get("sql_text").isBlank())
                    .count();
            assertEquals(100, nonEmptySql, "所有记录的 sql_text 不应为空");

            Set<String> cats = parsedRecords.stream()
                    .map(r -> r.get("category"))
                    .collect(Collectors.toSet());
            assertTrue(cats.containsAll(Set.of("DDL", "DML", "QUERY", "VIEW", "REPORT", "ETL")),
                    "应包含所有 6 种分类: " + cats);

            log.info("=== 导入结果 ===");
            log.info("解析记录数: {}", parsedRecords.size());
            log.info("SQL 总行数: {}", totalSqlLines);
            log.info("分类分布: {}", parsedRecords.stream()
                    .collect(Collectors.groupingBy(r -> r.get("category"), Collectors.counting())));

        } catch (IOException e) {
            fail("读取测试数据文件失败: " + e.getMessage(), e);
        }
    }

    @Test
    @Order(2)
    @DisplayName("Step 2: 数据质量验证")
    void testDataQuality() {
        assertNotNull(parsedRecords, "请先运行 Step 1");

        Set<String> allRefs = parsedRecords.stream()
                .filter(r -> r.get("tables_referenced") != null && !r.get("tables_referenced").isBlank())
                .flatMap(r -> Arrays.stream(r.get("tables_referenced").split(",")))
                .map(String::trim)
                .collect(Collectors.toSet());

        assertTrue(allRefs.contains("dim_product"), "应引用 dim_product");
        assertTrue(allRefs.contains("fact_trade"), "应引用 fact_trade");
        assertTrue(allRefs.contains("fact_position"), "应引用 fact_position");

        Map<String, List<Map<String, String>>> byCategory = parsedRecords.stream()
                .collect(Collectors.groupingBy(r -> r.get("category")));

        List<Map<String, String>> views = byCategory.getOrDefault("VIEW", List.of());
        assertTrue(views.size() >= 15, "应有至少 15 个 VIEW");

        boolean hasMv = views.stream()
                .anyMatch(v -> v.getOrDefault("sql_text", "").contains("MATERIALIZED VIEW"));
        assertTrue(hasMv, "应有物化视图");

        List<Map<String, String>> dmls = byCategory.getOrDefault("DML", List.of());
        for (Map<String, String> dml : dmls) {
            assertTrue(dml.get("sql_text").trim().toUpperCase().startsWith("INSERT")
                            || dml.get("sql_text").trim().toUpperCase().startsWith("WITH"),
                    "DML 应以 INSERT 或 WITH 开头");
        }

        List<Map<String, String>> ddls = byCategory.getOrDefault("DDL", List.of());
        for (Map<String, String> ddl : ddls) {
            assertTrue(ddl.get("sql_text").trim().toUpperCase().startsWith("CREATE"),
                    "DDL 应以 CREATE 开头");
        }

        boolean hasRecursive = parsedRecords.stream()
                .anyMatch(r -> r.getOrDefault("sql_text", "").contains("RECURSIVE"));
        assertTrue(hasRecursive, "应有递归 CTE SQL");

        boolean hasWindowFunc = parsedRecords.stream()
                .anyMatch(r -> r.getOrDefault("sql_text", "").contains("OVER ("));
        assertTrue(hasWindowFunc, "应有窗口函数");

        Set<String> allTables = new HashSet<>();
        for (Map<String, String> rec : parsedRecords) {
            String ref = rec.get("tables_referenced");
            if (ref != null) {
                Arrays.stream(ref.split(","))
                        .map(String::trim).filter(s -> !s.isEmpty())
                        .forEach(allTables::add);
            }
            String aff = rec.get("tables_affected");
            if (aff != null) {
                Arrays.stream(aff.split(","))
                        .map(String::trim).filter(s -> !s.isEmpty())
                        .forEach(allTables::add);
            }
        }

        log.info("=== 数据质量报告 ===");
        log.info("表名总数: {}", allTables.size());
        log.info("RECURSIVE CTE: {}", hasRecursive);
        log.info("窗口函数: {}", hasWindowFunc);
        log.info("物化视图: {}", hasMv);

        assertTrue(totalSqlLines >= 1800,
                "SQL 总行数应 >= 1800 (目标 2000+), 实际: " + totalSqlLines);
    }

    @Test
    @Order(3)
    @DisplayName("Step 3: SQL 血缘分析")
    void testSqlLineage() {
        assertNotNull(sqlLineageService, "SqlLineageService 注入失败");
        assertNotNull(parsedRecords, "请先运行 Step 1");

        List<String> sampleSqls = parsedRecords.subList(0, 5).stream()
                .map(r -> r.get("sql_text"))
                .filter(s -> s != null && !s.isBlank())
                .toList();

        for (int i = 0; i < sampleSqls.size(); i++) {
            String sql = sampleSqls.get(i);
            log.info("分析 SQL #{} (前 80 字符): {}...", i + 1,
                    sql.substring(0, Math.min(80, sql.length())).replace("\n", " "));

            SqlLineageResult result = sqlLineageService.analyzeLineage(sql);
            assertNotNull(result, "血缘分析结果不应为 null");
            assertNotNull(result.getOriginalSql(), "应保留原始 SQL");
            log.info("  -> 摘要: {}", result.getSummary());
        }
    }

    @Test
    @Order(4)
    @DisplayName("Step 4: 导出结果到 Excel (List<List<Object>> 直写)")
    void testExportResults() throws IOException {
        assertNotNull(parsedRecords, "请先运行 Step 1");

        // Build export rows with List<List<String>> — handles nulls safely
        List<List<String>> rows = new ArrayList<>();
        for (Map<String, String> rec : parsedRecords) {
            String sqlText = rec.get("sql_text");
            if (sqlText == null) sqlText = "";
            String preview = sqlText.length() > 100
                    ? sqlText.substring(0, 100).replace("\n", " ") + "..."
                    : sqlText.replace("\n", " ");

            List<String> row = new ArrayList<>();
            row.add(rec.get("sql_id") != null ? rec.get("sql_id") : "");
            row.add(rec.get("category") != null ? rec.get("category") : "");
            row.add(preview);
            row.add(rec.get("description") != null ? rec.get("description") : "");
            row.add(rec.get("tables_referenced") != null ? rec.get("tables_referenced") : "");
            row.add(rec.get("tables_affected") != null ? rec.get("tables_affected") : "");
            row.add("");
            rows.add(row);
        }

        List<List<String>> head = List.of(
                List.of("sql_id"), List.of("category"), List.of("sql_text_preview"),
                List.of("description"), List.of("tables_referenced"),
                List.of("tables_affected"), List.of("lineage_summary")
        );

        try (FileOutputStream fos = new FileOutputStream(outputExcelFile)) {
            EasyExcel.write(fos).head(head).sheet("pipeline_output").doWrite(rows);
        }

        assertTrue(outputExcelFile.exists(), "导出文件应已生成");
        assertTrue(outputExcelFile.length() > 0, "导出文件不应为空");
        log.info("导出成功: {} ({} bytes)", outputExcelFile.getAbsolutePath(), outputExcelFile.length());
    }

    @Test
    @Order(5)
    @DisplayName("Step 5: 全链路验证总结")
    void testPipelineSummary() {
        log.info("=== 全链路测试总结 ===");
        log.info("测试数据文件: {}", testExcelFile.getAbsolutePath());
        log.info("输出文件: {}", outputExcelFile.getAbsolutePath());
        log.info("SQL 语句数: {}", totalSqlStatements);
        log.info("SQL 总行数: {}", totalSqlLines);

        Set<String> allTables = new HashSet<>();
        Set<String> affectedTables = new HashSet<>();
        for (Map<String, String> rec : parsedRecords != null ? parsedRecords : List.<Map<String, String>>of()) {
            String ref = rec.get("tables_referenced");
            if (ref != null) {
                Arrays.stream(ref.split(","))
                        .map(String::trim).filter(s -> !s.isEmpty())
                        .forEach(allTables::add);
            }
            String aff = rec.get("tables_affected");
            if (aff != null) {
                Arrays.stream(aff.split(","))
                        .map(String::trim).filter(s -> !s.isEmpty())
                        .forEach(affectedTables::add);
            }
        }

        log.info("引用表总数: {}", allTables.size());
        log.info("受影响的表: {}", affectedTables);

        if (allTables.contains("dim_product") && allTables.contains("dim_counterparty")
                && allTables.contains("fact_trade") && allTables.contains("fact_position")
                && allTables.contains("fact_market_price")) {
            log.info("数据模型完整性: ✅ 金融领域核心表已全部覆盖且关联");
        } else {
            log.warn("数据模型完整性: ⚠️ 部分核心表缺失");
        }

        assertTrue(totalSqlLines >= 1800, "SQL 总行数达预期: " + totalSqlLines);
        assertTrue(affectedTables.contains("fact_trade")
                && affectedTables.contains("fact_position")
                && affectedTables.contains("fact_market_price"),
                "核心事实表应在 DDL/ETL 中被创建或更新");
    }
}
