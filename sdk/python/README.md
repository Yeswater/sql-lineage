# SQL 血缘分析平台 Python SDK

提供便捷的 API 调用方式，封装 HTTP 请求和响应解析。

## 安装

```bash
pip install sqllineage-sdk
```

## 使用示例

```python
from sqllineage_sdk import SqlLineageClient

# 创建客户端
client = SqlLineageClient("http://localhost:8080")

# 分析 SQL 血缘
result = client.analyze_sql("SELECT a, b FROM t1")
print(f"源表: {result.source_tables}")
print(f"目标表: {result.target_tables}")

# 影响分析
impact = client.analyze_impact("dwd.fact_order")
print(f"下游影响: {impact.direct_downstream}")

# 存储过程分析
proc = client.analyze_procedure("""
    CREATE OR REPLACE FUNCTION sp_etl()
    LANGUAGE plpgsql AS $$
    BEGIN
        INSERT INTO dwd.fact_order SELECT * FROM ods.orders;
    END;
    $$;
""")
print(f"内部 SQL 数: {len(proc.inner_sqls)}")
```

## API 参考

| 方法 | 说明 |
|------|------|
| `analyze_sql(sql_text)` | 分析 SQL 血缘 |
| `analyze_impact(table_name, depth)` | 影响分析 |
| `analyze_trace(table_name, depth)` | 溯源分析 |
| `analyze_procedure(procedure_text)` | 存储过程分析 |
| `analyze_dbt_model(model_name, template_sql)` | dbt 模型分析 |
| `get_dashboard_stats()` | 获取工作台统计 |
