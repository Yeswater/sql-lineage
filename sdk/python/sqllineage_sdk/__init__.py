"""
SQL 血缘分析平台 Python SDK

提供便捷的 API 调用方式，封装 HTTP 请求和响应解析。
支持血缘分析、影响分析、溯源分析、存储过程分析等功能。

使用示例：
    from sqllineage_sdk import SqlLineageClient

    client = SqlLineageClient("http://localhost:8080")

    # 分析 SQL 血缘
    result = client.analyze_sql("SELECT a, b FROM t1")
    print(result.source_tables)

    # 影响分析
    impact = client.analyze_impact("dwd.fact_order")
    print(impact.direct_downstream)
"""

from __future__ import annotations

import json
from dataclasses import dataclass, field
from typing import Any
from urllib.request import Request, urlopen
from urllib.parse import urlencode, quote


@dataclass
class SqlLineageResult:
    """血缘分析结果"""
    summary: str = ""
    source_tables: list[dict] = field(default_factory=list)
    target_tables: list[dict] = field(default_factory=list)
    relations: list[dict] = field(default_factory=list)


@dataclass
class ImpactResult:
    """影响分析结果"""
    table: dict = field(default_factory=dict)
    direct_downstream: list[dict] = field(default_factory=list)
    total_affected_n: int = 0


@dataclass
class TraceResult:
    """溯源分析结果"""
    table: dict = field(default_factory=dict)
    direct_upstream: list[dict] = field(default_factory=list)
    total_affected_n: int = 0


@dataclass
class ProcedureResult:
    """存储过程解析结果"""
    inner_sqls: list[dict] = field(default_factory=list)
    merged_source_tables: list[str] = field(default_factory=list)
    merged_target_tables: list[str] = field(default_factory=list)


@dataclass
class DashboardStats:
    """工作台统计数据"""
    total_analyses: int = 0
    today_analyses: int = 0
    table_count: int = 0
    error_count: int = 0


class SqlLineageError(Exception):
    """SQL 血缘分析 SDK 异常"""
    pass


class SqlLineageClient:
    """SQL 血缘分析客户端"""

    def __init__(self, base_url: str, timeout: int = 30):
        self.base_url = base_url.rstrip("/")
        self.timeout = timeout

    # ========== 血缘分析 ==========

    def analyze_sql(self, sql_text: str) -> SqlLineageResult:
        """分析 SQL 血缘（文本方式）"""
        data = self._post("/api/v1/sqllineage/analyze/sql", sql_text,
                          content_type="text/plain")
        return SqlLineageResult(**data)

    def analyze_sql_with_options(self, sql_text: str, dialect: str = "postgresql",
                                  enable_ai: bool = False) -> SqlLineageResult:
        """分析 SQL 血缘（请求体方式）"""
        body = {"sqlText": sql_text, "dialect": dialect, "enableAiEnhance": enable_ai}
        data = self._post("/api/v1/sqllineage/analyze", body)
        return SqlLineageResult(**data)

    # ========== 影响分析 ==========

    def analyze_impact(self, table_name: str, depth: int = 10) -> ImpactResult:
        """执行影响分析"""
        params = {"tableName": table_name, "depth": str(depth)}
        data = self._get("/api/v1/impact/analyze", params)
        return ImpactResult(
            table=data.get("table", {}),
            direct_downstream=data.get("directDownstream", []),
            total_affected_n=data.get("totalAffectedN", 0),
        )

    # ========== 溯源分析 ==========

    def analyze_trace(self, table_name: str, depth: int = 10) -> TraceResult:
        """执行溯源分析"""
        params = {"tableName": table_name, "depth": str(depth)}
        data = self._get("/api/v1/trace/analyze", params)
        return TraceResult(
            table=data.get("table", {}),
            direct_upstream=data.get("directUpstream", []),
            total_affected_n=data.get("totalAffectedN", 0),
        )

    # ========== 存储过程分析 ==========

    def analyze_procedure(self, procedure_text: str) -> ProcedureResult:
        """分析存储过程血缘"""
        data = self._post("/api/v1/sqllineage/analyze/procedure", procedure_text,
                          content_type="text/plain")
        return ProcedureResult(
            inner_sqls=data.get("innerSqls", []),
            merged_source_tables=data.get("mergedSourceTables", []),
            merged_target_tables=data.get("mergedTargetTables", []),
        )

    # ========== dbt 分析 ==========

    def analyze_dbt_model(self, model_name: str, template_sql: str,
                           model_mapping: dict[str, str] | None = None) -> SqlLineageResult:
        """分析 dbt 模型血缘"""
        body = {
            "modelName": model_name,
            "templateSql": template_sql,
            "modelMapping": model_mapping or {},
        }
        data = self._post("/api/v1/dbt/analyze", body)
        return SqlLineageResult(**data)

    # ========== 仪表盘 ==========

    def get_dashboard_stats(self) -> DashboardStats:
        """获取工作台统计数据"""
        data = self._get("/api/v1/sqllineage/dashboard/stats", {})
        return DashboardStats(**data)

    # ========== HTTP 工具方法 ==========

    def _get(self, path: str, params: dict[str, str]) -> dict[str, Any]:
        url = f"{self.base_url}{path}"
        if params:
            url += "?" + urlencode(params, safe=":/")
        return self._request(url)

    def _post(self, path: str, body: Any,
              content_type: str = "application/json") -> dict[str, Any]:
        url = f"{self.base_url}{path}"
        if isinstance(body, str) and content_type != "application/json":
            data = body.encode("utf-8")
        else:
            data = json.dumps(body).encode("utf-8")

        req = Request(
            url,
            data=data,
            headers={"Content-Type": content_type, "Accept": "application/json"},
            method="POST",
        )
        return self._request(url, req)

    def _request(self, url: str, req: Request | None = None) -> dict[str, Any]:
        try:
            if req is None:
                req = Request(url, headers={"Accept": "application/json"})
            with urlopen(req, timeout=self.timeout) as resp:
                raw = json.loads(resp.read().decode("utf-8"))
        except Exception as e:
            raise SqlLineageError(f"请求失败: {e}") from e

        if raw.get("code") != 200:
            raise SqlLineageError(f"业务错误: {raw.get('message', '未知错误')}")
        return raw.get("data", {})
