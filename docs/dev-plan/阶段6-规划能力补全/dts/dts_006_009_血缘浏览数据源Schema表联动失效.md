# DTS006-009：血缘浏览数据源 Schema/表联动失效

> **阶段**：阶段 6 — 规划能力补全
> **状态**：已修复
> **优先级**：P1 功能异常
> **发现日期**：2026-06-20
> **关联 US**：us_6_13_元数据树与导航整合

## 1. 现象描述

血缘浏览页选择数据源后表名下拉为空；Schema 筛选项不展示。期望：必须先选数据源；PostgreSQL 类需再选 Schema 后加载表；MySQL 类选数据源后直接加载表。

## 2. 复现步骤

1. 配置 MySQL / PostgreSQL 数据源并同步元数据。
2. 打开血缘浏览，选择数据源。
3. 观察表列表或 Schema 下拉是否为空。

## 3. 根因分析

1. `JdbcMetadataCollector` 跳过 `TABLE_SCHEM == null` 的表，MySQL JDBC 常返回 null，导致元数据未入库。
2. `MetadataSyncService` 用 `databaseName` 作为 schemaPattern，PostgreSQL 实际表在 `public` 等 schema，同步范围错误。
3. 前端 `v-if="schemas.length"` 隐藏 Schema 控件；有 Schema 的数据源在未选 Schema 时仍拉全量表，交互不符合要求。

## 4. 修复方案（长期最优）

- 采集：MySQL 用 catalog 补全 schema；PG 用 null pattern 扫描非系统 schema。
- 浏览 API：`listTables`/`listColumns` 按数据源类型区分是否带 schema 前缀。
- 前端：必选数据源；PG/ClickHouse 展示 Schema 且选后再加载表；MySQL 选源后直接加载表。

## 5. 涉及文件

- `JdbcMetadataCollector.java`、`MetadataSyncService.java`
- `MetadataBrowseFilterUseCase.java`、`TableMetadataMapper.java`、`TableMetadataMapper.xml`
- `DataBrowser.vue`（后由 US614 重构为左树，Schema 逻辑保留）

## 6. 验证标准

- MySQL 数据源：选源后表下拉有数据，无 Schema 行。
- PostgreSQL 数据源：选源后出现 Schema 下拉；选 Schema 后表下拉有数据。

## 7. 修复记录

- 2026-06-20：修复 JDBC 采集与血缘浏览联动；`mvn compile`、前端 build 通过。历史元数据需重新「同步元数据」。
