# plugin-easyexcel

Excel SQL 导入导出与血缘分析 SDK 集合 — 基于 Spring Boot 3 + Java 21 的三模块 Maven 项目。

---

## 模块概览

| 模块 | 技术栈 | 职责 |
|------|--------|------|
| **easyexcel-sdk** | Spring Boot 3 + EasyExcel 4.0.3 | Excel 导入解析 → 生成 SQL；模板导出 |
| **sql-lineage-sdk** | Spring Boot 3 + Spring AI OpenAI | 调用 OpenAI 兼容 API 分析 SQL 血缘 |
| **integration-sdk** | 依赖上面两个模块 | Excel → SQL → 血缘分析一站式编排 |

---

## 快速开始

### 环境要求

- JDK 21+
- Maven 3.8+
- 一个 OpenAI 兼容的 API key (兼容 DeepSeek / Qwen / 本地 LLM 等)

### 编译

```bash
mvn clean compile
```

### 运行各模块

#### easyexcel-sdk (端口 8081)

```bash
mvn -pl easyexcel-sdk spring-boot:run
```

#### sql-lineage-sdk (端口 8082)

```bash
AI_API_KEY=sk-your-key AI_BASE_URL=https://api.openai.com/v1 \
  mvn -pl sql-lineage-sdk spring-boot:run
```

#### integration-sdk (端口 8083)

```bash
AI_API_KEY=sk-your-key AI_BASE_URL=https://api.openai.com/v1 \
  mvn -pl integration-sdk spring-boot:run
```

---

## SDK 1: easyexcel-sdk

### 核心能力

1. **Excel 解析 → SQL 生成**
   - 支持指定 sheet 名称或序号
   - 支持列名映射（Excel 列名 → 数据库字段名）
   - 自动推断数据类型（数字、浮点、日期、字符串）
   - 支持 NULL 值跳过 / 空值处理

2. **Excel 导出**
   - 基于模板文件填充导出
   - 无模板则自动生成表头导出

### REST API

```
POST /api/easyexcel/parse
  Content-Type: multipart/form-data
  Params:
    file       - Excel 文件
    sheetName  - (可选) Sheet 名称
    sheetIndex - (可选) Sheet 序号
    tableName  - (可选, 默认 import_table) 目标表名
  Body (JSON):
    { "姓名": "name", "年龄": "age" }   ← 列名映射
```

### Service API

```java
@Autowired
private ExcelParserService parserService;
@Autowired
private ExcelExportService exportService;

// 解析 Excel 并生成 SQL
ExcelParseConfig parseConfig = ExcelParseConfig.builder()
    .sheetName("Sheet1")
    .columnMapping(Map.of("姓名", "name", "年龄", "age"))
    .build();
SqlGenerateConfig sqlConfig = SqlGenerateConfig.builder()
    .tableName("user")
    .build();
ExcelImportResult result = parserService.parseAndGenerateSql(inputStream, parseConfig, sqlConfig);

// 导出 Excel
ExportTemplateConfig exportConfig = ExportTemplateConfig.builder()
    .headers(List.of("ID", "名称"))
    .fieldNames(List.of("id", "name"))
    .sheetName("数据")
    .build();
exportService.exportSimple(headers, fieldNames, dataList, "Sheet1", response);
```

### 注解说明

```java
@ExcelColumn(value = "姓名", required = true)
private String name;

@ExcelColumn(index = 1)
private Integer age;
```

---

## SDK 2: sql-lineage-sdk

### 核心能力

- 调用任意 OpenAI 兼容 API 进行 SQL 血缘分析
- 支持环境变量配置：`AI_API_KEY`、`AI_BASE_URL`、`AI_MODEL`
- 返回结构化的血缘关系（源表、目标表、字段级映射）

### 配置

```yaml
spring:
  ai:
    openai:
      api-key: ${AI_API_KEY}
      base-url: ${AI_BASE_URL}
      chat:
        options:
          model: ${AI_MODEL:gpt-4o-mini}
          temperature: 0.1
```

### REST API

```
POST /api/sqllineage/analyze
  Body (JSON):
    { "sqlText": "SELECT a.id, b.name FROM table_a a JOIN table_b b ON a.id = b.id" }

POST /api/sqllineage/analyze/sql
  Body (plain text):
    SELECT * FROM users WHERE age > 18
```

### 返回结构

```json
{
  "originalSql": "SELECT ...",
  "summary": "从 table_a, table_b ...",
  "sourceTables": [
    { "tableName": "table_a", "alias": "a", "type": "table", "columns": ["id"] },
    { "tableName": "table_b", "alias": "b", "type": "table", "columns": ["name", "id"] }
  ],
  "targetTables": [],
  "relations": [
    { "sourceTable": "table_a", "sourceColumn": "id",
      "targetTable": "table_b", "targetColumn": "id",
      "relationType": "join" }
  ]
}
```

### Service API

```java
@Autowired
private SqlLineageService lineageService;

SqlLineageResult result = lineageService.analyzeLineage("SELECT * FROM users");
```

---

## SDK 3: integration-sdk

### 核心能力

- 上传 Excel → 自动解析生成 SQL → 调用 AI 分析血缘 → 返回完整结果
- 直接输入 SQL 文本分析血缘

### REST API

```
POST /api/integration/excel-lineage
  Content-Type: multipart/form-data
  Params:
    file       - Excel 文件
    tableName  - (可选) 目标表名, 默认 import_table
    sheetName  - (可选) Sheet 名称
    sheetIndex - (可选) Sheet 序号

POST /api/integration/sql-lineage
  Body (plain text): SQL 文本
```

---

## 项目结构

```
plugin-easyexcel/
├── pom.xml                         # 父 POM
├── easyexcel-sdk/
│   ├── pom.xml
│   └── src/main/java/com/wateryes/easyexcel/
│       ├── EasyExcelSdkApplication.java
│       ├── annotation/ExcelColumn.java
│       ├── controller/ExcelSdkController.java
│       ├── model/
│       │   ├── ExcelParseConfig.java
│       │   ├── SqlGenerateConfig.java
│       │   ├── ExcelImportResult.java
│       │   └── ExportTemplateConfig.java
│       ├── service/
│       │   ├── ExcelParserService.java
│       │   └── ExcelExportService.java
│       └── impl/
│           ├── ExcelParserServiceImpl.java
│           └── ExcelExportServiceImpl.java
├── sql-lineage-sdk/
│   ├── pom.xml
│   └── src/main/java/com/wateryes/sqllineage/
│       ├── SqlLineageSdkApplication.java
│       ├── config/SpringAiConfig.java
│       ├── controller/SqlLineageController.java
│       ├── model/
│       │   ├── SqlLineageRequest.java
│       │   ├── SqlLineageResult.java
│       │   ├── LineageTableNode.java
│       │   ├── LineageRelation.java
│       │   ├── TableSchema.java
│       │   └── ColumnInfo.java
│       └── service/
│           ├── SqlLineageService.java
│           └── impl/SqlLineageServiceImpl.java
└── integration-sdk/
    ├── pom.xml
    └── src/main/java/com/wateryes/integration/
        ├── IntegrationSdkApplication.java
        ├── controller/ExcelSqlLineageController.java
        ├── model/
        │   ├── IntegrationRequest.java
        │   └── IntegrationResult.java
        └── service/
            ├── ExcelSqlLineageService.java
            └── impl/ExcelSqlLineageServiceImpl.java
```

---

## 扩展指南

- **切换模型供应商**: 修改 `sql-lineage-sdk` 的 `application.yml` 中 `spring.ai.openai.base-url` 可指向 DeepSeek / Qwen 等第三方 API
- **增加 SQL 方言**: 在 `SqlLineageRequest` 中传入 `dialect` 字段，AI 会自动适配
- **批量导出优化**: `ExcelExportServiceImpl` 支持模板填充，大量数据可改为分页写入
