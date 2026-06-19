"""
SQLGlot Sidecar — 基于 FastAPI 的血缘分析微服务

提供三个接口：
  POST /parse       - 执行 SQL 血缘分分析
  GET  /health      - 健康检查
  GET  /dialects    - 返回支持的方言列表
  POST /detect-dialect - 自动检测 SQL 方言

启动方式：
  uvicorn main:app --host 0.0.0.0 --port 8081
"""

from __future__ import annotations

import logging
import time
from typing import Any

from fastapi import FastAPI, HTTPException
from pydantic import BaseModel, Field

from analyzer import SUPPORTED_DIALECTS, analyze_lineage, detect_dialect

# ============================================================
# 日志配置
# ============================================================

logging.basicConfig(
    level=logging.INFO,
    format="%(asctime)s [%(levelname)s] %(name)s: %(message)s",
)
logger = logging.getLogger("sqlglot-sidecar")

# ============================================================
# FastAPI 应用
# ============================================================

app = FastAPI(
    title="SQLGlot Sidecar",
    description="基于 SQLGlot 的血缘分析微服务，支持 30+ 方言",
    version="1.0.0",
)


# ============================================================
# 请求/响应模型
# ============================================================

class ParseRequest(BaseModel):
    """解析请求"""
    sql: str = Field(..., description="SQL 语句")
    dialect: str = Field("postgres", description="SQL 方言（如 postgres, mysql, spark）")
    metadata: dict[str, Any] = Field(default_factory=dict, description="可选的 schema 元数据")


class ParseResponse(BaseModel):
    """解析响应"""
    tables: dict[str, list[dict]] = Field(..., description="源表/目标表列表")
    columns: list[dict] = Field(default=[], description="字段级血缘映射")
    confidence: str = Field("SQLGLOT_HIGH", description="置信度")
    errors: list[str] = Field(default=[], description="解析错误列表")


class HealthResponse(BaseModel):
    """健康检查响应"""
    status: str = "ok"
    version: str = "1.0.0"
    sqlglot_version: str = ""
    dialect_count: int = 0
    uptime_seconds: float = 0.0


class DialectsResponse(BaseModel):
    """方言列表响应"""
    dialects: list[str]
    count: int


class DetectRequest(BaseModel):
    """方言检测请求"""
    sql: str = Field(..., description="SQL 语句")


class DetectResponse(BaseModel):
    """方言检测响应"""
    dialect: str
    sql_snippet: str = ""


# ============================================================
# 应用状态
# ============================================================

_START_TIME = time.time()

import sqlglot  # noqa: E402 — 需要 app 初始化后才能 import
_SQLGLOT_VERSION: str = getattr(sqlglot, "__version__", "unknown")


# ============================================================
# 接口实现
# ============================================================


@app.post("/parse", response_model=ParseResponse)
async def parse_sql(req: ParseRequest) -> ParseResponse:
    """
    解析 SQL 语句，返回血缘分析结果

    基于 SQLGlot AST 遍历，提取源表/目标表/字段映射关系。
    """
    if not req.sql or not req.sql.strip():
        raise HTTPException(status_code=400, detail="SQL 语句不能为空")

    start = time.time()
    result = analyze_lineage(req.sql, dialect=req.dialect, metadata=req.metadata)
    elapsed = time.time() - start
    logger.info(
        "解析完成: dialect=%s, sql_len=%d, source_tables=%d, target_tables=%d, columns=%d, elapsed=%.2fms",
        req.dialect, len(req.sql), len(result.source_tables), len(result.target_tables),
        len(result.column_mappings), elapsed * 1000,
    )

    return ParseResponse(
        tables={
            "sourceTables": [t.to_dict() for t in result.source_tables],
            "targetTables": [t.to_dict() for t in result.target_tables],
        },
        columns=[c.to_dict() for c in result.column_mappings],
        confidence=result.confidence,
        errors=result.errors,
    )


@app.get("/health", response_model=HealthResponse)
async def health() -> HealthResponse:
    """健康检查"""
    return HealthResponse(
        status="ok",
        version="1.0.0",
        sqlglot_version=_SQLGLOT_VERSION,
        dialect_count=len(SUPPORTED_DIALECTS),
        uptime_seconds=round(time.time() - _START_TIME, 2),
    )


@app.get("/dialects", response_model=DialectsResponse)
async def list_dialects() -> DialectsResponse:
    """返回支持的方言列表"""
    return DialectsResponse(dialects=SUPPORTED_DIALECTS, count=len(SUPPORTED_DIALECTS))


@app.post("/detect-dialect", response_model=DetectResponse)
async def detect(req: DetectRequest) -> DetectResponse:
    """
    自动检测 SQL 的方言

    基于 SQL 文本特征关键词匹配，返回最可能的方言名称。
    """
    if not req.sql or not req.sql.strip():
        raise HTTPException(status_code=400, detail="SQL 语句不能为空")

    dialect = detect_dialect(req.sql)
    return DetectResponse(
        dialect=dialect,
        sql_snippet=req.sql[:100],
    )
