"""
SQLGlot 血缘分分析核心逻辑

基于 SQLGlot AST 遍历，提取：
- 源表（source tables）：SELECT/FROM/JOIN 中引用的表
- 目标表（target tables）：INSERT/UPDATE/DELETE/CREATE 操作的表
- 字段级映射：列级别的血缘关系
- 置信度评估：基于解析完整度

支持方言：postgres, mysql, spark, bigquery, hive, snowflake, redshift, presto, duckdb, sqlite, mssql, oracle 等 30+ 种
"""

from __future__ import annotations

import re
from typing import Any

import sqlglot
from sqlglot import exp
from sqlglot.expressions import Expression

# sqlglot>=25 中 DIALECTS 可能为 dict 或 list，兼容两种版本
_raw_dialects = sqlglot.dialects.DIALECTS
if isinstance(_raw_dialects, dict):
    SUPPORTED_DIALECTS: list[str] = sorted(d for d in _raw_dialects.keys() if not d.startswith("_"))
else:
    SUPPORTED_DIALECTS: list[str] = sorted(d for d in _raw_dialects if not d.startswith("_"))

_DIALECT_ALIASES: dict[str, str] = {
    "pg": "postgres",
    "postgresql": "postgres",
    "sparksql": "spark",
    "prestodb": "presto",
    "trino": "presto",
    "mssql": "tsql",
    "sqlserver": "tsql",
}


def _resolve_truncate_expression_class() -> type[Expression] | None:
    """
    兼容不同 sqlglot 版本：30.x 使用 TruncateTable，旧版可能为 Truncate。
    """
    truncate_cls = getattr(exp, "Truncate", None)
    if truncate_cls is None:
        truncate_cls = getattr(exp, "TruncateTable", None)
    return truncate_cls


_TRUNCATE_EXPRESSION_CLS = _resolve_truncate_expression_class()


def normalize_dialect(dialect: str) -> str:
    """规范化方言名称"""
    lower = dialect.lower().replace("-", "").replace("_", "")
    return _DIALECT_ALIASES.get(lower, lower)


# ============================================================
# 数据模型
# ============================================================

class TableRef:
    """表引用"""
    __slots__ = ("name", "alias", "catalog", "db")

    def __init__(self, name: str, alias: str = "", catalog: str = "", db: str = ""):
        self.name = name
        self.alias = alias
        self.catalog = catalog
        self.db = db

    def qualified_name(self) -> str:
        parts = [p for p in (self.catalog, self.db, self.name) if p]
        return ".".join(parts)

    def to_dict(self) -> dict:
        return {
            "tableName": self.qualified_name(),
            "alias": self.alias,
            "catalog": self.catalog,
            "db": self.db,
        }


class ColumnMapping:
    """字段映射关系"""
    __slots__ = ("source_table", "source_column", "target_table", "target_column", "relation_type", "confidence")

    def __init__(
        self,
        source_table: str = "",
        source_column: str = "",
        target_table: str = "",
        target_column: str = "",
        relation_type: str = "DIRECT",
        confidence: str = "SQLGLOT_HIGH",
    ):
        self.source_table = source_table
        self.source_column = source_column
        self.target_table = target_table
        self.target_column = target_column
        self.relation_type = relation_type
        self.confidence = confidence

    def to_dict(self) -> dict:
        return {
            "sourceTable": self.source_table,
            "sourceColumn": self.source_column,
            "targetTable": self.target_table,
            "targetColumn": self.target_column,
            "relationType": self.relation_type,
            "confidence": self.confidence,
        }


class LineageResult:
    """血缘分析结果"""

    def __init__(self):
        self.source_tables: list[TableRef] = []
        self.target_tables: list[TableRef] = []
        self.column_mappings: list[ColumnMapping] = []
        self.confidence: str = "SQLGLOT_HIGH"
        self.errors: list[str] = []

    def to_dict(self) -> dict:
        return {
            "tables": {
                "sourceTables": [t.to_dict() for t in self.source_tables],
                "targetTables": [t.to_dict() for t in self.target_tables],
            },
            "columns": [c.to_dict() for c in self.column_mappings],
            "confidence": self.confidence,
            "errors": self.errors,
        }


# ============================================================
# AST 遍历与血缘提取
# ============================================================


def _extract_table_ref(node: exp.Table) -> TableRef:
    """从 Table AST 节点提取表引用"""
    return TableRef(
        name=node.name,
        alias=node.alias or "",
        catalog=node.catalog or "",
        db=node.db or "",
    )


def _resolve_table(expression: Expression, default_table: str = "") -> str:
    """从表达式中解析表名"""
    if isinstance(expression, exp.Column):
        table = expression.table
        return table if table else default_table
    return default_table


def _resolve_physical_source(source_ref: str, result: LineageResult) -> str:
    """将子查询别名等解析为物理源表名"""
    if not source_ref:
        return ""
    for table in result.source_tables:
        qualified = table.qualified_name()
        if source_ref in (qualified, table.name, table.alias):
            return qualified
    if len(result.source_tables) == 1:
        return result.source_tables[0].qualified_name()
    return source_ref


def analyze_lineage(sql: str, dialect: str = "postgres", metadata: dict | None = None) -> LineageResult:
    """
    对单条 SQL 执行血缘分分析

    参数:
        sql: SQL 语句
        dialect: 方言名称（如 postgres, mysql, spark）
        metadata: 可选的 schema 元数据

    返回:
        LineageResult 对象
    """
    result = LineageResult()
    metadata = metadata or {}

    # 解析 AST
    try:
        ast = sqlglot.parse_one(sql, dialect=dialect)
    except sqlglot.errors.ParseError as e:
        result.errors.append(f"SQLGlot 解析失败: {e}")
        result.confidence = "SQLGLOT_MEDIUM"
        return result

    # 根据语句类型提取表
    stmt_type = type(ast).__name__

    # ---- SELECT / WITH ----
    if isinstance(ast, (exp.Select, exp.With)):
        _analyze_select(ast, result, target_table=metadata.get("default_target_table", ""))

    # ---- INSERT ----
    elif isinstance(ast, exp.Insert):
        target = ast.find(exp.Table)
        if target:
            result.target_tables.append(_extract_table_ref(target))
        _analyze_select(ast, result, target_table=result.target_tables[0].qualified_name() if result.target_tables else "")

    # ---- UPDATE ----
    elif isinstance(ast, exp.Update):
        target = ast.find(exp.Table)
        if target:
            result.target_tables.append(_extract_table_ref(target))
        # UPDATE 中的 SET 子句字段映射
        for eq in ast.find_all(exp.EQ):
            if isinstance(eq.left, exp.Column) and isinstance(eq.right, exp.Column):
                raw_source = _resolve_table(eq.right, "")
                result.column_mappings.append(ColumnMapping(
                    source_table=_resolve_physical_source(raw_source, result),
                    source_column=eq.right.name,
                    target_table=result.target_tables[0].qualified_name() if result.target_tables else "",
                    target_column=eq.left.name,
                ))
        # 提取 FROM 子句中的物理源表（含子查询内部表，不含子查询别名）
        for table in ast.find_all(exp.Table):
            if table is not target:
                ref = _extract_table_ref(table)
                if not any(t.qualified_name() == ref.qualified_name() for t in result.source_tables):
                    result.source_tables.append(ref)

    # ---- DELETE ----
    elif isinstance(ast, exp.Delete):
        for table in ast.find_all(exp.Table):
            result.source_tables.append(_extract_table_ref(table))

    # ---- CREATE ... AS SELECT / CREATE TABLE ----
    elif isinstance(ast, exp.Create):
        kind = str(ast.args.get("kind") or "").upper()
        # SCHEMA/DATABASE 等非表对象创建语句不产生血缘表节点
        if kind in ("SCHEMA", "DATABASE", "INDEX", "ROLE", "USER", "SEQUENCE"):
            return result
        target = ast.find(exp.Table)
        if target:
            result.target_tables.append(_extract_table_ref(target))
        select = ast.find(exp.Select)
        if select:
            _analyze_select(select, result, target_table=result.target_tables[0].qualified_name() if result.target_tables else "")

    # ---- MERGE ----
    elif isinstance(ast, exp.Merge):
        target = ast.find(exp.Table)
        if target:
            result.target_tables.append(_extract_table_ref(target))
        using = ast.args.get("using")
        if using:
            for table in using.find_all(exp.Table):
                if table is not target:
                    result.source_tables.append(_extract_table_ref(table))

    # ---- DDL: ALTER / DROP / TRUNCATE ----
    elif isinstance(ast, (exp.Alter, exp.Drop)) or (
            _TRUNCATE_EXPRESSION_CLS is not None and isinstance(ast, _TRUNCATE_EXPRESSION_CLS)
    ):
        table = ast.find(exp.Table)
        if table:
            result.target_tables.append(_extract_table_ref(table))

    # ---- 未知类型：尝试通用提取 ----
    else:
        for table in ast.find_all(exp.Table):
            result.target_tables.append(_extract_table_ref(table))

    return result


def _analyze_select(node: exp.Expression, result: LineageResult, target_table: str = "") -> None:
    """分析 SELECT 查询中的表和字段"""
    # 提取 FROM/JOIN 中的源表
    for table in node.find_all(exp.Table):
        if table.find_ancestor(exp.Subquery):
            continue  # 跳过子查询中的表引用
        result.source_tables.append(_extract_table_ref(table))

    # 提取字段映射（SELECT 列表中的列）
    select = node.find(exp.Select)
    if select:
        for named_select in select.find_all(exp.Alias):
            alias_name = named_select.alias or named_select.name
            if isinstance(named_select.this, exp.Column):
                result.column_mappings.append(ColumnMapping(
                    source_table=_resolve_table(named_select.this, result.source_tables[0].qualified_name() if result.source_tables else ""),
                    source_column=named_select.this.name,
                    target_table=target_table if target_table else (result.target_tables[0].qualified_name() if result.target_tables else ""),
                    target_column=alias_name,
                ))

    # 提取 WHERE 条件中的列
    where = node.find(exp.Where)
    if where:
        for col in where.find_all(exp.Column):
            if not any(m.source_column == col.name and m.target_column == "" for m in result.column_mappings):
                result.column_mappings.append(ColumnMapping(
                    source_table=_resolve_table(col, result.source_tables[0].qualified_name() if result.source_tables else ""),
                    source_column=col.name,
                    target_table="",
                    target_column="",
                    relation_type="CONDITION",
                    confidence="SQLGLOT_MEDIUM",
                ))


# ============================================================
# 方言自动识别
# ============================================================

# 方言特征关键词
_DIALECT_SIGNATURES: list[tuple[re.Pattern, str]] = [
    (re.compile(r"\bARRAY_AGG\b", re.I), "postgres"),
    (re.compile(r"\bSTRING_AGG\b", re.I), "postgres"),
    (re.compile(r"\bDATE_TRUNC\b", re.I), "postgres"),
    (re.compile(r"\bGETDATE\b", re.I), "mssql"),
    (re.compile(r"\bTOP\s+\d+\b", re.I), "mssql"),
    (re.compile(r"\bSYSTIMESTAMP\b", re.I), "oracle"),
    (re.compile(r"\bNVL\b", re.I), "oracle"),
    (re.compile(r"\bTO_CHAR\b", re.I), "oracle"),
    (re.compile(r"\bDATE_FORMAT\b", re.I), "mysql"),
    (re.compile(r"\bUNIX_TIMESTAMP\b", re.I), "mysql"),
    (re.compile(r"\bFROM_UNIXTIME\b", re.I), "mysql"),
    (re.compile(r"\bDATETIME\(.*\)", re.I), "mysql"),
    (re.compile(r"\bCLUSTER BY\b", re.I), "spark"),
    (re.compile(r"\bDISTRIBUTE BY\b", re.I), "spark"),
    (re.compile(r"\bSORT BY\b", re.I), "spark"),
    (re.compile(r"\bWINDOW\s+\w+\s+AS\b", re.I), "spark"),
    (re.compile(r"\bGENERATE\s+.*ARRAY\b", re.I), "bigquery"),
    (re.compile(r"\bUNNEST\b", re.I), "bigquery"),
    (re.compile(r"\bCREATE\s+TEMP\s+FUNCTION\b", re.I), "bigquery"),
    (re.compile(r"\bTRANSFORM\b", re.I), "hive"),
    (re.compile(r"\bLATERAL VIEW\b", re.I), "hive"),
    (re.compile(r"\bROW FORMAT\b", re.I), "hive"),
    (re.compile(r"\bSTORED AS\b", re.I), "hive"),
    (re.compile(r"\bPARTITIONED BY\b", re.I), "hive"),
    (re.compile(r"\bCLUSTERED BY\b", re.I), "hive"),
    (re.compile(r"\bDATE_PART\b", re.I), "redshift"),
    (re.compile(r"\bLISTAGG\b", re.I), "redshift"),
    (re.compile(r"\bTRY_CAST\b", re.I), "presto"),
    (re.compile(r"\bJSON_EXTRACT_SCALAR\b", re.I), "presto"),
    (re.compile(r"\bSPLIT_PART\b", re.I), "presto"),
    (re.compile(r"\bARRAY_CONTAINS\b", re.I), "spark"),
    (re.compile(r"\bILIKE\b", re.I), "postgres"),
    (re.compile(r"\bSIMILAR TO\b", re.I), "postgres"),
    (re.compile(r"\b`[^`]+`", re.I), "mysql"),
    (re.compile(r"\b\[.*\]", re.I), "tsql"),
]


def detect_dialect(sql: str) -> str:
    """
    根据 SQL 文本特征自动检测方言

    检测逻辑：
    1. 遍历方言特征签名表，匹配关键词
    2. 返回命中数最多的方言
    3. 无匹配时返回 'postgres'（默认）
    """
    scores: dict[str, int] = {}
    for pattern, dialect in _DIALECT_SIGNATURES:
        if pattern.search(sql):
            scores[dialect] = scores.get(dialect, 0) + 1

    if scores:
        return max(scores, key=scores.get)
    return "postgres"
