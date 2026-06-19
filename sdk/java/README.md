# SQL 血缘分析平台 Java SDK

提供便捷的 API 调用方式，封装 HTTP 请求和响应解析。

## 安装

### Maven

```xml
<dependency>
    <groupId>com.wateryes</groupId>
    <artifactId>sql-lineage-sdk</artifactId>
    <version>1.0.0</version>
</dependency>
```

### Gradle

```groovy
implementation 'com.wateryes:sql-lineage-sdk:1.0.0'
```

## 使用示例

```java
SqlLineageClient client = new SqlLineageClient("http://localhost:8080");

// 分析 SQL 血缘
SqlLineageClient.SqlLineageResult result = client.analyzeSql("SELECT a, b FROM t1");
System.out.println("源表: " + result.sourceTables());

// 影响分析
SqlLineageClient.ImpactResult impact = client.analyzeImpact("dwd.fact_order", 10);
System.out.println("下游影响: " + impact.totalAffectedN());

// 获取工作台统计
SqlLineageClient.DashboardStats stats = client.getDashboardStats();
System.out.println("分析总数: " + stats.totalAnalyses());
```

## API 参考

| 方法 | 说明 |
|------|------|
| `analyzeSql(sqlText)` | 分析 SQL 血缘 |
| `analyzeImpact(tableName, depth)` | 影响分析 |
| `analyzeTrace(tableName, depth)` | 溯源分析 |
| `analyzeProcedure(procedureText)` | 存储过程分析 |
| `analyzeDbtModel(modelName, templateSql)` | dbt 模型分析 |
| `getDashboardStats()` | 获取工作台统计 |
