# SQL 血缘分析平台系统设计文档

> 版本：v1.0  
> 日期：2026-06-18  
> 状态：初稿

---

## 目录

1. [项目背景与目标](#1-项目背景与目标)
2. [竞品与开源项目分析](#2-竞品与开源项目分析)
3. [传统 SQL 血缘解析的局限](#3-传统-sql-血缘解析的局限)
4. [AI 大模型 + 传统解析混合方案](#4-ai-大模型--传统解析混合方案)
5. [业务设计](#5-业务设计)
6. [功能设计](#6-功能设计)
7. [页面设计](#7-页面设计)
8. [技术选型](#8-技术选型)
9. [混合解析引擎设计](#9-混合解析引擎设计)
10. [数据模型](#10-数据模型)
11. [接口设计](#11-接口设计)
12. [部署架构](#12-部署架构)
13. [演进路线图](#13-演进路线图)

---

## 1. 项目背景与目标

### 1.1 现状

SQL 血缘分析平台当前已实现以下基础能力：

- **SQL 血缘分析**：用户输入单条 SQL，通过 AI 大模型（DeepSeek）分析表级和字段级血缘
- **Excel 导入分析**：上传 Excel 文件，解析后生成 INSERT SQL，再进行血缘分析
- **JSON 导入分析**：上传 JSON 文件，支持 SQL 文本提取模式和数据转 SQL 模式
- **血缘图可视化**：基于 D3.js 的力导向/分层图展示表节点和字段关系
- **数据库导入**：从数据库导入表元数据作为基线
- **AI 智能对话**：基于分析上下文的 AI 问答助手
- **流程编排**：基于 Spring AI Alibaba Graph 的 StateGraph 流程编排，支持 SQL 规范化、去重、AI 分析、持久化等节点
- **异步处理**：基于 RocketMQ 的消息队列异步处理批量分析
- **流程跟踪**：前端实时查看分析流程节点状态
- **错误重试**：错误日志记录与手动重试

目前血缘分析完全依赖 AI 大模型（DeepSeek）进行，**缺乏确定性解析引擎**。

### 1.2 业务痛点

| 痛点 | 说明 |
|------|------|
| AI 结果不稳定 | 同一 SQL 多次分析结果可能不一致，无法通过审计 |
| 字段级精度不足 | 复杂 JOIN、多层 CTE 场景下 AI 可能遗漏或错映射字段 |
| 解析不可审计 | 无法向监管方证明「字段 x 一定来自于表 y」 |
| 无离线高吞吐能力 | 全部依赖 AI API，大规模 SQL 分析成本高、延迟大 |
| 无法处理模板化 SQL | dbt/Jinja/宏展开场景需 AI 单独处理 |

### 1.3 建设目标

构建**传统解析引擎 + AI 大模型混合驱动**的企业级 SQL 血缘分析平台：

| 目标 | 说明 |
|------|------|
| 精确性 | 字段级血缘准确率 >= 95%（传统引擎兜底） |
| 可审计性 | 血缘结果可复现、可追溯、每条关系可标注置信度 |
| 混合智能 | 传统引擎处理标准 SQL，AI 处理非标准/复杂/语义场景 |
| 大吞吐 | 离线批处理 1000+ SQL/分钟，在线单条 < 10s |
| 易集成 | 支持 API/SDK/Hook 三种集成方式 |
| 可扩展 | 插件化方言支持，SQL 类型热扩展 |

---

## 2. 竞品与开源项目分析

### 2.1 核心项目对比

| 项目 | 类型 | 解析引擎 | 列级血缘 | 方言 | 优势 | 不足 |
|------|------|---------|---------|------|------|------|
| **DataHub** | 元数据平台 | SQLGlot + Schema-Aware | 97-99% | 30+ | 精确度最高 | 部署重、Java 集成成本高 |
| **sqllineage** | 血缘库 | sqlfluff AST | 好 | 30+ | 轻量、纯 Python | 无 schema 时精度下降 |
| **OpenMetadata** | 治理平台 | 3 引擎级联 | 好 | 50+ | 覆盖广 | 列级仍有限 |
| **GSP/SQLFlow** | 商业引擎 | 自研 GSP | 精确 | 20+ | 存储过程支持极强 | 商业授权 |
| **dbt** | 转换工具 | ref/source 依赖 | Cloud | 50+ | 天然 DAG 图 | 仅限 dbt 项目 |
| **Apache Atlas** | 治理平台 | Hook 拦截 | Hive | 5-6 | Hadoop 深度集成 | 生态封闭 |

### 2.2 对本项目的启发

1. **DataHub 的 schema-aware 模式**：解析时查询元数据消除列歧义，是提高准确率的关键。
2. **sqllineage 的 DAG 数据结构**：networkx 有向图存储中间表和多跳关系，轻量有效。
3. **OpenMetadata 的级联解析策略**：多引擎依次尝试，最大化覆盖。
4. **GSP 的存储过程支持**：商业级方案参考。
5. **dbt 的 ref/source 抽象**：模块化 SQL 管理思路。
6. **AI + 确定性引擎的混合模式**：业界共识方向。

---

## 3. 传统 SQL 血缘解析的局限

### 3.1 解析器层面的问题

```mermaid
flowchart TD
    A[传统SQL解析器] --> B[无法处理的问题]
    B --> C[方言覆盖有限\n每新增方言需扩展语法]
    B --> D[模板化SQL不支持\ndbt/Jinja/macro无法解析]
    B --> E[自定义UDF/函数\n解析器无对应规则]
    B --> F[动态SQL/存储过程\n变量拼接无法静态分析]
    B --> G[非SQL脚本\nPython/Shell等不支持]
```

### 3.2 元数据依赖问题

| 场景 | 依赖 | 无元数据时的表现 |
|------|------|-----------------|
| `SELECT *` | 需要表 schema 展开列 | 只能标记为 `*`，无法追踪具体列 |
| 多表同名列 | 需要知道列所属表 | 歧义，可能指向错误的表 |
| 表达式列名推导 | 需要知道函数输出类型 | 无法推导 `func(a) AS b` 中 b 的类型 |
| CTE 嵌套引用 | 需要展开 CTE 定义 | 深层嵌套时列映射错误 |
| 视图展开 | 需要视图定义 SQL | 只能看到视图名，看不到内部列映射 |

### 3.3 实际效果对比

| 场景 | 传统解析器 | AI 大模型 |
|------|-----------|----------|
| `SELECT a.col1 FROM a JOIN b ON a.id=b.id` | 精确列级映射 | 可能遗漏 |
| `SELECT func(a, b) AS c FROM t` | 需 UDF 注册 | 能推理意图 |
| 100 行嵌套 CTE + 窗口函数 | 精确但有性能瓶颈 | 偶有遗漏 |
| `SELECT * FROM ...` | 需 schema 展开 | 能猜测列 |
| dbt `{{ ref('m1') }}` | 语法错误 | 可理解模板 |
| 存储过程含变量拼接 | 部分支持 | 理解较好 |

---

## 4. AI 大模型 + 传统解析混合方案

### 4.1 混合架构核心理念

```
                    ┌─────────────────────────────────┐
                    │          血缘分析请求              │
                    └──────────┬──────────────────────┘
                               │
                    ┌──────────▼──────────┐
                    │   SQL 预处理层       │
                    │  - 规范化/格式化     │
                    │  - 模板展开(AI)      │
                    │  - 方言识别          │
                    └──────────┬──────────┘
                               │
                    ┌──────────▼──────────┐
                    │   并行双通道分析      │
                    └──────────┬──────────┘
                               │
              ┌────────────────┼────────────────┐
              ▼                ▼                ▼
     ┌─────────────────┐ ┌─────────────────┐ ┌─────────────────┐
     │  传统解析器通道   │ │  AI 分析通道    │ │  增强验证通道    │
     │                  │ │                 │ │                  │
     │ SQLGlot AST解析  │ │ DeepSeek 模型   │ │ 结果对比与融合   │
     │ 规则引擎遍历     │ │ Few-shot 提示   │ │ 冲突消解        │
     │ 元数据消歧       │ │ CoT 推理        │ │ 置信度标注       │
     │ 确定性输出       │ │ 语义补充        │ │ 人工审核标记     │
     └────────┬────────┘ └────────┬────────┘ └────────┬────────┘
              └───────────────────┼───────────────────┘
                                  │
                    ┌──────────────▼──────────────┐
                    │     血缘结果统一融合           │
                    │  - 表级/字段级关系融合          │
                    │  - 置信度评分                  │
                    │  - 解析来源标注(parser/AI/hybrid)│
                    └──────────────┬──────────────┘
                                  │
                    ┌──────────────▼──────────────┐
                    │     结果持久化与输出           │
                    └─────────────────────────────┘
```

### 4.2 混合方案解决的典型问题

| 问题类型 | 传统引擎 | AI 模型 | 混合方案 |
|---------|---------|---------|---------|
| 标准 SQL 字段级血缘 | 精确 | 可能有误 | 以传统引擎为准，AI 做语义补充 |
| 非标准方言 | 失败 | 可解析 | AI 翻译为标准 SQL → 传统引擎解析 |
| `SELECT *` | 需 schema | 猜测 | AI 猜测 → 传统引擎校验 |
| 模板化 SQL | 失败 | 可处理 | AI 展开模板 → 传统引擎解析 |
| 复杂表达式 | 精确但难解释 | 可解释 | 传统引擎精确追踪，AI 提供语义解释 |
| 大规模批处理 | 高吞吐 | 成本高 | 传统引擎处理 80% 标准 SQL，AI 处理 20% 异常 |
| 审计需求 | 可复现 | 不可复现 | 以传统引擎结果作为审计基准 |
| 自定义 UDF | 需注册 | 可推理 | AI 推理 UDF 语义 → 注册后传统引擎也可处理 |

### 4.3 置信度评分体系

```java
public enum ConfidenceLevel {
    PARSER_HIGH,    // 传统引擎精确解析，可审计
    PARSER_MEDIUM,  // 传统引擎解析但有歧义（如无 schema 的 SELECT *）
    AI_HIGH,        // AI 分析且多轮验证一致
    AI_MEDIUM,      // AI 单次分析
    AI_LOW,         // AI 分析但有不一致或不确定的警告
    HYBRID,         // 传统引擎 + AI 交叉验证一致
    CONFLICT        // 传统引擎与 AI 结果冲突（需人工审核）
}
```

### 4.4 混合处理流程

```mermaid
sequenceDiagram
    participant User as 用户
    participant Pre as 预处理模块
    participant Parser as 传统解析器(SQLGlot)
    participant AI as AI模块(DeepSeek)
    participant Fusion as 结果融合引擎
    participant Store as 持久化

    User->>Pre: 输入SQL
    Pre->>Pre: SQL规范化/方言识别/模板展开
    
    par 并行分析
        Pre->>Parser: 发送SQL
        Parser->>Parser: AST解析+规则遍历
        Parser-->>Fusion: 确定性血缘结果+置信度PARSER_HIGH
    and
        Pre->>AI: 发送SQL+上下文
        AI->>AI: Few-shot提示+CoT推理
        AI-->>Fusion: AI血缘结果+置信度AI_MEDIUM
    end
    
    Fusion->>Fusion: 结果对比与融合
    Fusion->>Fusion: 冲突检测与消解
    Fusion->>Fusion: 置信度标注
    Fusion->>Store: 持久化融合结果
    
    Store-->>User: 返回最终血缘结果
```

---

## 5. 业务设计

### 5.1 用户角色

| 角色 | 职责 | 核心功能 |
|------|------|---------|
| **数据开发工程师** | 日常 SQL 开发与血缘分析 | SQL 在线分析、血缘图查看、影响分析 |
| **数据治理工程师** | 数据资产管理、合规审计 | 批量导入分析、审计报告、血缘追溯 |
| **数据分析师** | 数据使用与报表开发 | AI 智能问答、数据分析解读 |
| **数据架构师** | 数据流设计与优化 | 全链路影响分析、数据建模建议 |
| **系统管理员** | 平台管理与监控 | 数据源管理、系统配置、监控告警 |

### 5.2 核心业务场景

```mermaid
flowchart LR
    subgraph 场景A[场景A：在线SQL分析]
        A1[输入SQL] --> A2[实时混合分析] --> A3[查看血缘图]
    end
    
    subgraph 场景B[场景B：批量血缘导入]
        B1[上传SQL文件/Excel/JSON] --> B2[异步批量解析] --> B3[血缘列表与搜索]
    end
    
    subgraph 场景C[场景C：数据影响分析]
        C1[选择目标表/列] --> C2[下游影响追踪] --> C3[影响报告导出]
    end
    
    subgraph 场景D[场景D：AI智能分析]
        D1[录入SQL] --> D2[NL问答解释] --> D3[优化建议]
    end
    
    subgraph 场景E[场景E：数据源集成]
        E1[配置数据库连接] --> E2[自动采集元数据] --> E3[基线元数据血缘增强]
    end
```

### 5.3 核心业务流程

```
SQL 文本 → 预处理（规范化+方言识别）
    ↓
并行分析（传统引擎 + AI）
    ↓
结果融合（对比+消解+置信度）
    ↓
持久化（图数据库存储）
    ↓
前端展示（血缘图 + 表格 + AI解读）
    ↓
交互分析（点击节点/边查看详情、影响分析、溯源分析）
```

---

## 6. 功能设计

### 6.1 功能全景图

```
SQL 血缘分析平台
├── 血缘解析中心
│   ├── 在线 SQL 分析（单条/批量）
│   ├── 混合解析引擎（传统 + AI）
│   ├── SQL 预处理（规范化/方言识别/模板展开）
│   ├── 元数据消歧（库表 schema 查询）
│   └── 结果融合与置信度评分
├── 数据源管理
│   ├── 数据库连接管理（PostgreSQL/MySQL/ClickHouse 等）
│   ├── 元数据同步（表结构/列信息/索引）
│   ├── SQL 采集（查询日志/慢查询）
│   └── 数据源血缘自动追踪
├── 批量导入与集成
│   ├── SQL 文件批量导入
│   ├── Excel 导入（数据转 SQL 模式）
│   ├── JSON 导入（SQL 提取模式 / 数据转 SQL 模式）
│   ├── API 集成（REST / SDK）
│   ├── Git 仓库集成（采集项目 SQL）
│   └── 定时调度（周期性扫描）
├── 血缘可视化
│   ├── D3.js 血缘图（表级/字段级）
│   ├── 影响分析图（上游 → 下游）
│   ├── 溯源分析图（下游 → 上游）
│   ├── 全链路拓扑图
│   ├── 节点/边交互（点击查看详情）
│   └── SVG/Excel 导出
├── AI 智能分析
│   ├── AI 血缘对话（上下文感知问答）
│   ├── SQL 语义解释（自然语言）
│   ├── 影响分析语义解读
│   ├── SQL 优化建议
│   └── 数据建模建议
├── 审计与管理
│   ├── 分析历史与搜索
│   ├── 错误日志与重试
│   ├── 任务流程跟踪
│   ├── 线程池/队列监控
│   ├── 置信度标注与审计标记
│   └── 血缘报告导出（PDF/Excel）
└── 系统管理
    ├── 用户与权限
    ├── 数据源配置
    ├── 解析规则配置
    ├── AI 模型配置
    └── 系统监控与告警
```

### 6.2 核心功能模块详述

#### 6.2.1 在线 SQL 血缘分析

- **输入**：单条或多条 SQL，支持文本输入和文件上传
- **处理**：
  - 混合引擎并行分析
  - 支持记忆上下文（关联同一批次的前后 SQL）
  - 历史分析结果缓存与去重（MD5）
- **输出**：
  - 表级血缘：源表 → 目标表映射
  - 字段级血缘：具体列的映射关系
  - SQL 类型识别（DDL/DML/DQL）
  - 置信度评分与解析来源标注

#### 6.2.2 混合解析引擎

详见第 9 章「混合解析引擎设计」。

#### 6.2.3 血缘可视化与分析

- **血缘图谱**：D3.js 分层布局，源表/目标表/基表分色，边标注关系类型
- **影响分析**：选择任意表/列，向下游追踪所有受影响的对象
- **溯源分析**：选择任意表/列，向上游追踪所有来源
- **交互**：节点缩放/拖拽/点击详情/高亮路径
- **导出**：SVG 矢量图 / Excel 多 Sheet 报告（含图谱 PNG + 数据表）

#### 6.2.4 批量导入

| 导入源 | 模式 | 处理流程 |
|--------|------|---------|
| SQL 文件 (.sql) | 直接提取 | 文件拆分 → 逐条 SQL 分析 |
| Excel (.xlsx/.xls) | 数据转 SQL | 解析行数据 → 生成 INSERT SQL → 血液分析 |
| JSON (.json) | SQL 提取 | 提取指定字段 SQL 文本 → 血缘分析 |
| JSON (.json) | 数据转 SQL | 数据行 → INSERT SQL → 血缘分析 |
| Git 仓库 | SQL 采集 | 扫描仓库中的 .sql / .py / .java 文件 → 提取 SQL → 分析 |

#### 6.2.5 AI 智能分析

- **血缘对话**：基于当前分析上下文的自然语言问答
- **SQL 解释**：AI 解读 SQL 语义和业务逻辑
- **影响分析解读**：AI 解释「修改某表会产生什么影响」
- **优化建议**：索引建议、写法优化、性能提示
- **对比分析**：AI 比较多次分析结果差异

#### 6.2.6 数据源管理

- **连接管理**：CRUD 数据库连接
- **元数据同步**：定时/手动同步表结构、列信息、索引、主外键
- **SQL 采集**：通过查询日志/审计日志采集实时 SQL
- **基线存储**：导入的元数据作为血缘分析的 schema 基线

---

## 7. 页面设计

### 7.1 页面总览

| 页面 | 路由 | 说明 |
|------|------|------|
| 工作台 | `/` | 平台核心入口，统计概览 + 快捷操作 |
| 分析列表 | `/analyses` | 分析历史列表，搜索/筛选/删除 |
| 分析详情 | `/analyses/:id` | SQL 详情 + 血缘图 + 表/字段关系 |
| 影响分析 | `/impact` | 选择对象分析上下游影响 |
| 溯源分析 | `/trace` | 选择对象向上追溯数据来源 |
| 数据源管理 | `/datasources` | 数据库连接 CRUD + 元数据同步 |
| 批量导入 | `/import` | Excel/JSON/SQL 文件批量导入 |
| 错误日志 | `/errors` | 错误记录查看与重试 |
| 流程跟踪 | `/flow-tracking` | 异步任务流程节点实时状态 |
| AI 对话 | `/chat` | AI 智能分析对话（独立页面） |
| 系统监控 | `/monitor` | 线程池/队列/API 调用统计 |
| 系统设置 | `/settings` | 解析引擎/AI 模型/规则配置 |

### 7.2 页面设计详述

#### 7.2.1 工作台（首页）

```
┌─────────────────────────────────────────────────────────────┐
│  顶部导航: [Logo]  [工作台] [分析列表] [影响分析] [数据源] ...  [头像▼]  │
├─────────────────────────────────────────────────────────────┤
│  欢迎语: 上午好，张三 ✓                                    │
│                                                             │
│  ┌──────────┐ ┌──────────┐ ┌──────────┐ ┌──────────┐      │
│  │  分析总数  │ │  今日新增  │ │  涉及表数  │ │  错误数   │      │
│  │   1,284   │ │    37    │ │   456    │ │    3     │      │
│  └──────────┘ └──────────┘ └──────────┘ └──────────┘      │
│                                                             │
│  ┌─────────────────────────────────┐  ┌───────────────────┐ │
│  │  快速分析                        │  │  最近分析          │ │
│  │  [选择数据源▼] [SQL 输入框......]  │  │  ┌────────────────┐│ │
│  │  [分析]                          │  │  │ 10:32 CREATE... ││ │
│  │                                  │  │  │ 10:15 INSERT... ││ │
│  │                                  │  │  │ 09:58 SELECT... ││ │
│  │                                  │  │  └────────────────┘│ │
│  └─────────────────────────────────┘  └───────────────────┘ │
│                                                             │
│  ┌───────────────────────────────────────────────────────┐  │
│  │  热门表血缘快照（最近 7 天）                           │  │
│  │  [D3.js 迷你血缘图 - 仅显示高频表节点]                │  │
│  └───────────────────────────────────────────────────────┘  │
└─────────────────────────────────────────────────────────────┘
```

#### 7.2.2 分析列表

```
┌─────────────────────────────────────────────────────────────┐
│  < 返回工作台                                                │
│                                                             │
│  分析历史                              [搜索...] [筛选▼]     │
│                                                             │
│  ┌─────────────────────────────────────────────────────────┐│
│  │ ID │ SQL 预览                    │ 涉及表    │ 时间    ││
│  ├─────────────────────────────────────────────────────────┤│
│  │ 1  │ INSERT INTO dw_ord...      │ ord, dw   │ 10:32  ││
│  │ 2  │ CREATE VIEW v_user_...     │ user,ord  │ 10:15  ││
│  │ 3  │ WITH cte AS (SELECT ...)   │ prod,cat  │ 09:58  ││
│  │ ...                                                    ││
│  └─────────────────────────────────────────────────────────┘│
│                                                             │
│  分页: [<] [1] [2] [3] ... [>]  共 1284 条                    │
│                                                             │
│  批量操作: [批量导入] [导出 Excel] [删除选中]                 │
└─────────────────────────────────────────────────────────────┘
```

#### 7.2.3 分析详情

```
┌─────────────────────────────────────────────────────────────┐
│  < 返回列表                        [SVG] [Excel] [AI 对话▼]  │
├─────────────────────────────────────────────────────────────┤
│  ┌───── 左栏 (SQL + 摘要 + 节点) ───┐ ┌─── 右栏 (血缘图) ───┐ │
│  │ SQL 语句                          │ │                     │ │
│  │ ┌─────────────────────────────┐  │ │  [D3.js 血缘图]     │ │
│  │ │ WITH cte AS (               │  │ │  ┌──────┐           │ │
│  │ │   SELECT a.id, b.name       │  │ │  │ ord │           │ │
│  │ │   FROM orders a             │  │ │  └──┬───┘           │ │
│  │ │   JOIN users b ON a.uid=b.id│  │ │     │select         │ │
│  │ │ )                           │  │ │  ┌──▼───┐           │ │
│  │ │ INSERT INTO dw_orders SELECT│  │ │  │ cte  │           │ │
│  │ │ * FROM cte                  │  │ │  └──┬───┘           │ │
│  │ └─────────────────────────────┘  │ │     │insert         │ │
│  │                                  │ │  ┌──▼─────┐         │ │
│  │  摘要：从 orders 和 users 关联后  │ │  │dw_ord  │         │ │
│  │  插入 dw_orders                  │ │  └────────┘         │ │
│  │                                  │ │                     │ │
│  │  表节点 (3)          置信度: HIGH │ │                     │ │
│  │  🔵 ord (source)                │ │                     │ │
│  │  🔵 users (source)              │ │                     │ │
│  │  🟢 dw_orders (target)          │ │                     │ │
│  │                                  │ │                     │ │
│  │  字段关系 (3)                     │ │                     │ │
│  │  ord.id → dw_orders.id          │ │                     │ │
│  │  users.name → dw_orders.name    │ │                     │ │
│  └──────────────────────────────────┘ └─────────────────────┘ │
└─────────────────────────────────────────────────────────────┘
```

#### 7.2.4 影响分析

```
┌─────────────────────────────────────────────────────────────┐
│  < 返回                                              [导出]  │
├─────────────────────────────────────────────────────────────┤
│  影响分析                                                     │
│                                                             │
│  选择分析对象: [表名▼] [列名▼] [确认]                          │
│                                                             │
│  ┌─────────────────────────────────────────────────────────┐│
│  │  影响路径: orders → dw_orders → dw_orders_summary → rpt ││
│  │                                                         ││
│  │  [D3.js 下游传播图 - 从选定节点向下游高亮展开]             ││
│  │                                                         ││
│  │  直接下游: dw_orders (INSERT)                            ││
│  │  间接下游: dw_orders_summary, rpt_daily                  ││
│  │  共影响 3 张表, 12 个字段                                 ││
│  └─────────────────────────────────────────────────────────┘│
│                                                             │
│  ┌─── 受影响对象列表 ──────────────────────────────────────┐ │
│  │  表名             列              距离   关系类型        │ │
│  │  dw_orders        id, name, amt   1      INSERT        │ │
│  │  dw_order_sum     total_amt        2      CTAS          │ │
│  │  rpt_daily        order_cnt        3      CTAS          │ │
│  └─────────────────────────────────────────────────────────┘ │
└─────────────────────────────────────────────────────────────┘
```

#### 7.2.5 数据源管理

```
┌─────────────────────────────────────────────────────────────┐
│  数据源管理                           [+ 新增数据源] [同步]   │
├─────────────────────────────────────────────────────────────┤
│  ┌─────────────────────────────────────────────────────────┐│
│  │ 数据源名称    类型        状态    最后同步    操作        ││
│  ├─────────────────────────────────────────────────────────┤│
│  │ 生产库-PG    PostgreSQL  ●在线   10:30     [同步] [编辑] ││
│  │ 分析库-CK    ClickHouse  ●在线   10:15     [同步] [编辑] ││
│  │ 数仓-MySQL   MySQL      ○离线   昨天      [连接] [编辑] ││
│  └─────────────────────────────────────────────────────────┘│
│                                                             │
│  数据源详情: [生产库-PG]                                      │
│  ┌─────────────────────────────────────────────────────────┐│
│  │  连接信息: jdbc:postgresql://10.0.1.100:5432/dw         ││
│  │  已同步表数: 47                                          ││
│  │                                                         ││
│  │  表列表:                                                 ││
│  │  schema  │ 表名         │ 列数 │ 状态      │             ││
│  │  public  │ orders      │ 12   │ 已同步    │             ││
│  │  public  │ users       │ 8    │ 已同步    │             ││
│  │  dw      │ dw_orders   │ 15   │ 已同步    │             ││
│  └─────────────────────────────────────────────────────────┘│
└─────────────────────────────────────────────────────────────┘
```

#### 7.2.6 批量导入

```
┌─────────────────────────────────────────────────────────────┐
│  批量导入                                                     │
├─────────────────────────────────────────────────────────────┤
│  ┌───── 导入选项卡 ───────────────────────────────────────┐ │
│  │  [SQL文件]  [Excel]  [JSON]  [Git仓库]                 │ │
│  └─────────────────────────────────────────────────────────┘ │
│                                                             │
│  ┌─────────────────────────────────────────────────────────┐│
│  │  选择文件: [选择文件]  支持 .sql / .zip / .tar.gz        ││
│  │                                                         ││
│  │  配置选项:                                               ││
│  │  ☐ 按文件名为单位分析                                    ││
│  │  ☑ 自动识别方言                                         ││
│  │  ☑ 启用 AI 增强                                         ││
│  │  ☐ 模板展开 (dbt/Jinja)                                  ││
│  │                                                         ││
│  │  [开始导入]                                              ││
│  └─────────────────────────────────────────────────────────┘│
│                                                             │
│  导入进度:                                                  │
│  ┌─────────────────────────────────────────────────────────┐│
│  │  文件名         大小    状态     进度    操作            ││
│  │  create_tables 2.3MB  ● 解析中   45%    [取消]         ││
│  │  etl_jobs      1.1MB  ○ 等待     0%     [取消]         ││
│  └─────────────────────────────────────────────────────────┘│
└─────────────────────────────────────────────────────────────┘
```

#### 7.2.7 AI 对话

```
┌─────────────────────────────────────────────────────────────┐
│  AI 智能分析助手                                     [设置]  │
├─────────────────────────────────────────────────────────────┤
│                                                             │
│  ┌─────────────────────────────────────────────────────────┐│
│  │  我: 分析这条 SQL 的数据流向                              ││
│  │  助理: 该 SQL 从 orders 表和 users 表通过 LEFT JOIN      ││
│  │        关联后，将数据插入到 dw_orders 表...              ││
│  │                                                         ││
│  │  我: 如果我删除 orders.user_id 索引会有什么影响？         ││
│  │  助理: 根据血缘分析，user_id 是 orders 表关联 users 表   ││
│  │        的连接键，删除索引会导致 JOIN 性能下降...          ││
│  └─────────────────────────────────────────────────────────┘│
│                                                             │
│  [输入框................................................]    │
│  [发送]                                                      │
│                                                             │
│  建议问题:                                                   │
│  [解释 SQL] [影响分析] [优化建议] [字段溯源]                   │
└─────────────────────────────────────────────────────────────┘
```

---

## 8. 技术选型

### 8.1 确认技术栈

| 层级 | 技术 | 版本 | 说明 |
|------|------|------|------|
| **后端语言** | Java | 21 | 项目已有 |
| **后端框架** | Spring Boot | 3.3.5 | 项目已有 |
| **AI 框架** | Spring AI | 1.0.0 | 项目已有 |
| **Graph 编排** | Spring AI Alibaba Graph | 1.0.0.2 | 项目已有 |
| **AI 模型** | DeepSeek | V4 Pro | 项目已有 |
| **ORM** | MyBatis Plus | 3.5.14 | 项目已有 |
| **数据库** | PostgreSQL | 16 | 项目已有 |
| **缓存** | Redis | 7.x | 项目已有配置 |
| **消息队列** | RocketMQ | 5.x | 项目已有 |
| **前端框架** | Vue | 3.5.0 | 项目已有 |
| **UI 库** | Element Plus | 2.8.0 | 项目已有 |
| **可视化** | D3.js | 7.9.0 | 项目已有 |
| **路由** | Vue Router | 4.4.0 | 项目已有 |
| **HTTP** | Axios | 1.7.0 | 项目已有 |

### 8.2 新增技术依赖

| 技术 | 版本 | 用途 | 理由 |
|------|------|------|------|
| **SQLGlot** | (Java 封装或嵌入) | 传统 SQL 解析引擎 | 业界最佳开源解析器之一，DataHub 验证 97-99% 准确率 |
| **Easycharts / VChart** | 最新 | 图表增强 | 补充 D3.js 在统计图表方面的不足 |
| **JGraphT** | 1.5+ | 图分析库 | 替代现有 DAG 实现，提供更丰富的图算法（路径查找、拓扑排序、环路检测）|
| **MapStruct** | 1.5+ | 对象映射 | 领域层与持久层对象转换 |
| **Spring Boot Actuator** | 3.3.5 | 系统监控 | 线程池、健康检查、指标收集 |
| **Hutool** | 5.8+ | 工具类 | SQL 拆条、字符串处理、文件处理 |
| **PlantUML** | - | 设计图文档 | 文档中嵌入技术架构图 |

### 8.3 SQLGlot 集成方案

SQLGlot 是 Python 库，本项目集成方式有两种选择：

**方案一：Python Sidecar 方式（推荐）**

```
┌──────────────────┐     REST/gRPC     ┌────────────────────┐
│  Java 主服务      │ ◄──────────────► │  SQLGlot Sidecar   │
│  Spring Boot      │                  │  Python FastAPI     │
│  AI + 结果融合    │                  │  SQLGlot 解析引擎   │
└──────────────────┘                  └────────────────────┘
```

- 将 SQLGlot 封装为独立的 Python 微服务
- 通过 REST 或 gRPC 通信
- 使用 Docker 容器化部署
- 专业负责：SQL 解析、AST 遍历、规则引擎

**方案二：JSQLParser + 自定义增强**

```xml
<dependency>
    <groupId>com.github.jsqlparser</groupId>
    <artifactId>jsqlparser</artifactId>
    <version>5.0</version>
</dependency>
```

- 使用纯 Java 的 JSQLParser 替代 SQLGlot
- 不需要引入 Python 运行时
- 但方言支持不如 SQLGlot 广泛

**本设计推荐方案一**，理由如下：

| 对比 | SQLGlot Sidecar | JSQLParser |
|------|----------------|------------|
| 方言支持 | 30+（涵盖 MySQL/PG/Spark/BigQuery 等） | 10+（主要传统数据库） |
| CTE 解析 | 原生支持 | 有限支持 |
| 社区活跃度 | 高（DataHub 等使用） | 中 |
| 维护成本 | 需维护 sidecar 服务 | 直接依赖 |
| 精确度 | DataHub 验证 97-99% | 中 |

初期可先使用 JSQLParser 快速实现，后续替换为 SQLGlot Sidecar。

---

## 9. 混合解析引擎设计

### 9.1 引擎架构

```mermaid
flowchart TD
    subgraph Input[输入层]
        SQL[SQL 文本]
        Schema[Schema 元数据]
        Config[解析配置]
    end
    
    subgraph Pre[预处理层]
        Norm[SQL规范化]
        Dialect[方言识别]
        MD5[MD5去重检测]
        Expand[模板展开]
    end
    
    subgraph Parse[传统解析通道]
        Lexer[词法分析/Tokenize]
        AST[AST构建]
        Walker[规则引擎遍历]
        Lineage[血缘关系提取]
        Resolve[列消歧/Schema感知]
    end
    
    subgraph AI[AI分析通道]
        Prompt[提示工程构建]
        CoT[链式推理]
        Extract[结果结构化提取]
        Validate[自验证]
    end
    
    subgraph Fusion[融合层]
        Compare[结果对比]
        Score[置信度评分]
        Conflict[冲突检测]
        Merge[合并输出]
    end
    
    Input --> Pre
    Pre --> Parse
    Pre --> AI
    
    Schema --> Parse
    Config --> Parse
    Config --> AI
    
    Parse --> Fusion
    AI --> Fusion
    Fusion --> Output[血缘结果]
    
    Output --> Store[(数据库)]
    Store --> Viz[前端可视化]
```

### 9.2 解析规则引擎设计

设计基于 AST 的规则引擎，通过插件化规则实现各类 SQL 的血缘提取：

```java
public interface LineageRule {
    /**
     * 判断是否适用于当前 SQL 节点
     */
    boolean matches(ASTNode node, AnalysisContext context);
    
    /**
     * 执行规则，提取血缘关系
     */
    LineageResult apply(ASTNode node, AnalysisContext context);
    
    /**
     * 规则优先级（数字越小优先级越高）
     */
    int order();
}
```

**核心规则集：**

| 规则名称 | 匹配类型 | 功能 |
|---------|---------|------|
| SelectRule | SELECT | 提取 SELECT 列表列与 FROM/JOIN 的映射关系 |
| InsertSelectRule | INSERT...SELECT | 提取目标列与 SELECT 源列的对应 |
| CreateAsRule | CREATE...AS SELECT | 提取 CTAS 语句的字段级映射 |
| UpdateRule | UPDATE | 提取 SET 子句中的列依赖 |
| MergeRule | MERGE | 提取 MERGE 语句中的源/目标映射 |
| WithRule | CTE | CTE 展开与递归追踪 |
| JoinRule | JOIN | JOIN ON 条件中的列关联 |
| SubQueryRule | 子查询 | 子查询中列的外推 |
| FunctionRule | 函数调用 | 内置函数列输出映射 |
| WildcardRule | `SELECT *` | 通配符展开（依赖 schema）|

### 9.3 AI 提示工程设计

**系统提示词模板：**

```json
{
  "role": "system",
  "content": "你是 SQL 血缘分析专家。请按以下步骤分析 SQL：\n1. 识别 SQL 类型和主要操作\n2. 提取所有源表及其列\n3. 提取所有目标表及其列\n4. 建立字段级映射（源列 → 目标列）\n5. 标注关系类型（select/join/where/insert/update/expression）\n\n输出严格 JSON 格式：{sqlType, summary, sourceTables[], targetTables[], relations[]}"
}
```

**Few-shot 示例：**

```json
{
  "role": "user",
  "content": "SQL: INSERT INTO dws.daily_summary (date, total_revenue, order_count) SELECT o.order_date AS date, SUM(o.amount) AS total_revenue, COUNT(DISTINCT o.id) AS order_count FROM ods.orders o WHERE o.status = 'completed' GROUP BY o.order_date"
},
{
  "role": "assistant",
  "content": "{\"sqlType\": \"DML\", \"summary\": \"从 ods.orders 表按日期汇总已完成订单，计算总收入和订单数，插入到 dws.daily_summary\", \"sourceTables\": [{\"tableName\": \"ods.orders\", \"alias\": \"o\", \"type\": \"table\", \"columns\": [\"order_date\", \"amount\", \"id\", \"status\"]}], \"targetTables\": [{\"tableName\": \"dws.daily_summary\", \"alias\": \"\", \"type\": \"table\", \"columns\": [\"date\", \"total_revenue\", \"order_count\"]}], \"relations\": [{\"sourceTable\": \"ods.orders\", \"sourceColumn\": \"order_date\", \"targetTable\": \"dws.daily_summary\", \"targetColumn\": \"date\", \"relationType\": \"select\"}, {\"sourceTable\": \"ods.orders\", \"sourceColumn\": \"amount\", \"targetTable\": \"dws.daily_summary\", \"targetColumn\": \"total_revenue\", \"relationType\": \"expression\"}, {\"sourceTable\": \"ods.orders\", \"sourceColumn\": \"id\", \"targetTable\": \"dws.daily_summary\", \"targetColumn\": \"order_count\", \"relationType\": \"expression\"}]}"
}
```

### 9.4 融合策略

```java
public class LineageFusionEngine {
    
    public FusionResult fuse(ParserResult parserResult, AIResult aiResult, SchemaContext schema) {
        // 1. 表级血缘对比
        TableFusion tableFusion = fuseTableLineage(
            parserResult.getTableLineage(), 
            aiResult.getTableLineage()
        );
        
        // 2. 字段级血缘对比
        ColumnFusion columnFusion = fuseColumnLineage(
            parserResult.getColumnLineage(),
            aiResult.getColumnLineage()
        );
        
        // 3. 冲突检测
        List<Conflict> conflicts = detectConflicts(tableFusion, columnFusion);
        
        // 4. 置信度评分
        ConfidenceLevel confidence = computeConfidence(
            parserResult.hasSchema(), 
            conflicts.isEmpty(), 
            parserResult.coverage()
        );
        
        // 5. 合并输出
        return new FusionResult(
            columnFusion.getMergedLineage(),
            confidence,
            conflicts,
            parserResult.getSource()  // 审计：记录解析来源
        );
    }
}
```

**融合策略决策矩阵：**

| 引擎结果 | 冲突情况 | 融合策略 | 置信度 |
|---------|---------|---------|-------|
| 两者一致 | 无冲突 | 取共同结果 | HYBRID |
| 解析器有、AI 无 | AI 遗漏 | 取解析器结果 | PARSER_HIGH |
| 解析器无、AI 有 | 解析器不能处理 | 取 AI 结果（标记 AI） | AI_MEDIUM |
| 两者不一致 | 有冲突 | 标记冲突，提请人工审核 | CONFLICT |
| AI 能处理模板化 SQL | 解析器无结果 | 取 AI 翻译后解析器结果 | AI_HIGH |
| 解析器无 schema | 通配符 `*` 歧义 | 取 AI 猜测 | PARSER_MEDIUM |

---

## 10. 数据模型

### 10.0 Schema 命名约定

所有系统表统一存放在 `lineage` schema 下，与业务表物理隔离。血缘分析中表标识使用三级命名：

```text
datasource.schema.table
```

| 级别 | 字段 | 示例 |
|------|------|------|
| 数据源 | datasource_id / datasource.name | 生产库-PG / 分析库-CK |
| Schema | schema_name | public / ods / dwd / dws / ads |
| 表 | table_name | orders / fact_order / ws_order_daily |

系统表统一位于 `lineage` schema：
- `lineage.datasource`
- `lineage.table_metadata`
- `lineage.lineage_analysis`
- `lineage.lineage_table_node`
- `lineage.lineage_relation`
- `lineage.column_lineage_cache`
- `lineage.analysis_task`
- `lineage.analysis_error_log`
- `lineage.analysis_flow_node`
- `lineage.sql_collection_task`
- `lineage.lineage_review`
- `lineage.ingested_table`

---

### 10.1 核心表结构（扩展当前模型）

#### 10.1.1 数据集源表 `datasource`

```sql
CREATE TABLE lineage.datasource (
    id              BIGSERIAL       PRIMARY KEY,
    name            VARCHAR(128)    NOT NULL,       -- 数据源名称
    type            VARCHAR(32)     NOT NULL,       -- 类型: PostgreSQL/MySQL/ClickHouse
    host            VARCHAR(256)    NOT NULL,       -- 连接地址
    port            INTEGER         NOT NULL,
    database_name   VARCHAR(128),                   -- 数据库名
    username        VARCHAR(128),                   -- 连接用户名
    password        VARCHAR(256),                   -- 连接密码（加密存储）
    status          VARCHAR(16)     DEFAULT 'ONLINE', -- 状态: ONLINE/OFFLINE/ERROR
    last_sync_at    TIMESTAMP,                       -- 最后同步时间
    config_json     TEXT,                            -- 扩展配置
    created_at      TIMESTAMP       NOT NULL DEFAULT NOW(),
    updated_at      TIMESTAMP       NOT NULL DEFAULT NOW()
);
COMMENT ON TABLE lineage.datasource IS '数据集源';
```

#### 10.1.2 元数据同步表 `table_metadata`

```sql
CREATE TABLE lineage.table_metadata (
    id              BIGSERIAL       PRIMARY KEY,
    datasource_id   BIGINT          NOT NULL REFERENCES lineage.datasource(id),
    schema_name     VARCHAR(128)    DEFAULT 'public',
    table_name      VARCHAR(256)    NOT NULL,
    table_type      VARCHAR(32)     DEFAULT 'TABLE', -- TABLE/VIEW/MATERIALIZED_VIEW
    columns_json    TEXT            NOT NULL,        -- [{"name":"id","type":"bigint","comment":"主键"},...]
    primary_keys    TEXT,                             -- 主键列名 JSON 数组
    foreign_keys    TEXT,                             -- 外键 JSON
    index_info      TEXT,                             -- 索引信息
    table_comment   VARCHAR(512),
    sync_status     VARCHAR(16)     DEFAULT 'SYNCED', -- SYNCED/PENDING/ERROR
    sql_hash        VARCHAR(64),                     -- DDL hash(用于变更检测)
    created_at      TIMESTAMP       NOT NULL DEFAULT NOW(),
    updated_at      TIMESTAMP       NOT NULL DEFAULT NOW(),
    UNIQUE(datasource_id, schema_name, table_name)
);
COMMENT ON TABLE lineage.table_metadata IS '表元数据';
```

#### 10.1.3 血缘分析记录（扩展已有表 `lineage_analysis`）

新增字段：

```sql
ALTER TABLE lineage.lineage_analysis ADD COLUMN IF NOT EXISTS analyze_mode VARCHAR(16) DEFAULT 'AI_ONLY';
    -- 分析模式: AI_ONLY / PARSER_ONLY / HYBRID
ALTER TABLE lineage.lineage_analysis ADD COLUMN IF NOT EXISTS confidence VARCHAR(32) DEFAULT 'AI_MEDIUM';
    -- 置信度: HYBRID / PARSER_HIGH / PARSER_MEDIUM / AI_HIGH / AI_MEDIUM / CONFLICT
ALTER TABLE lineage.lineage_analysis ADD COLUMN IF NOT EXISTS parse_source VARCHAR(32) DEFAULT 'ai';
    -- 解析来源: parser / ai / hybrid
ALTER TABLE lineage.lineage_analysis ADD COLUMN IF NOT EXISTS datasource_id BIGINT REFERENCES lineage.datasource(id);
    -- 关联数据源
ALTER TABLE lineage.lineage_analysis ADD COLUMN IF NOT EXISTS parser_raw_json TEXT;
    -- 传统解析器原始输出（审计用）
ALTER TABLE lineage.lineage_analysis ADD COLUMN IF NOT EXISTS ai_raw_response TEXT;
    -- AI 原始响应（审计用）
```

#### 10.1.4 血缘关系表（扩展已有表 `lineage_relation`）

新增字段：

```sql
ALTER TABLE lineage.lineage_relation ADD COLUMN IF NOT EXISTS confidence VARCHAR(32) DEFAULT 'PARSER_HIGH';
    -- 单条关系的置信度
ALTER TABLE lineage.lineage_relation ADD COLUMN IF NOT EXISTS parse_source VARCHAR(32) DEFAULT 'parser';
    -- 解析来源: parser / ai / hybrid
ALTER TABLE lineage.lineage_relation ADD COLUMN IF NOT EXISTS expression_detail TEXT;
    -- 转换表达式详情（如 "SUM(amount) * 0.95"）
ALTER TABLE lineage.lineage_relation ADD COLUMN IF NOT EXISTS relation_sub_type VARCHAR(32);
    -- 子类型: direct/expression/aggregate/window/case_when/udf
```

#### 10.1.5 表节点表（扩展已有表 `lineage_table_node`）

新增字段：

```sql
ALTER TABLE lineage.lineage_table_node ADD COLUMN IF NOT EXISTS datasource_id BIGINT REFERENCES lineage.datasource(id);
ALTER TABLE lineage.lineage_table_node ADD COLUMN IF NOT EXISTS schema_name VARCHAR(128) DEFAULT 'public';
ALTER TABLE lineage.lineage_table_node ADD COLUMN IF NOT EXISTS database_name VARCHAR(128);
ALTER TABLE lineage.lineage_table_node ADD COLUMN IF NOT EXISTS table_comment VARCHAR(512);
```

#### 10.1.6 字段映射缓存表 `column_lineage_cache`

```sql
CREATE TABLE lineage.column_lineage_cache (
    id              BIGSERIAL       PRIMARY KEY,
    source_table    VARCHAR(256)    NOT NULL,
    source_column   VARCHAR(128)    NOT NULL,
    target_table    VARCHAR(256)    NOT NULL,
    target_column   VARCHAR(128)    NOT NULL,
    analysis_id     BIGINT          REFERENCES lineage.lineage_analysis(id),
    confidence      VARCHAR(32)     NOT NULL,
    parse_source    VARCHAR(32)     NOT NULL,
    expr_detail     TEXT,
    created_at      TIMESTAMP       NOT NULL DEFAULT NOW(),
    UNIQUE(source_table, source_column, target_table, target_column)
);
COMMENT ON TABLE lineage.column_lineage_cache IS '字段级血缘缓存（加速查询）';
```

### 10.2 Redis 缓存设计

| Key 模式 | 用途 | TTL |
|---------|------|-----|
| `lineage:analysis:{md5}` | SQL 分析结果缓存 | 24h |
| `lineage:schema:{ds}:{schema}.{table}` | 表 schema 缓存（ds 为 datasource_id，区分不同数据源的同名表） | 1h |
| `lineage:datasource:{id}` | 数据源连接缓存 | 30min |
| `lineage:session:{sessionId}` | AI 对话 Session | 2h |
| `lineage:lock:{taskId}` | 任务处理锁 | 5min |

### 10.3 RocketMQ 消息设计

| Topic | 用途 | 消息体 |
|-------|------|--------|
| `LINEAGE_ANALYSIS_REQUEST` | SQL 分析请求，消息体携带 datasourceId 用于三级标识 `datasource.schema.table` 消歧 | `{taskId, sqlText, index, mode, datasourceId}` |
| `LINEAGE_BATCH_IMPORT` | 批量导入任务 | `{taskId, fileType, fileUrl, config}` |
| `LINEAGE_SYNC_METADATA` | 元数据同步，schemaName 对应三级标识中的 schema 层 | `{datasourceId, schemaName}` |
| `LINEAGE_DELAYED_RETRY` | 延迟重试 | `{analysisId, retryCount}` |

> 血缘分析中所有表标识统一使用 `datasource.schema.table` 三级命名，datasourceId 和 schemaName 字段用于在消息传递中唯一确定源/目标表。

---

## 11. 接口设计

### 11.1 REST API 概览

| 模块 | 方法 | 路径 | 说明 |
|------|------|------|------|
| **血缘分析** | POST | `/api/v1/sqllineage/analyze` | 单条 SQL 分析（可指定分析模式） |
| | POST | `/api/v1/sqllineage/analyze/batch` | 批量分析 |
| | GET | `/api/v1/sqllineage/analyses` | 分页查询分析历史 |
| | GET | `/api/v1/sqllineage/analyses/{id}` | 查询分析详情 |
| | DELETE | `/api/v1/sqllineage/analyses/{id}` | 删除分析记录 |
| **影响分析** | GET | `/api/v1/sqllineage/impact/{tableName}` | 指定表的影响下游 |
| | GET | `/api/v1/sqllineage/impact/{tableName}/{column}` | 指定列的影响下游 |
| | GET | `/api/v1/sqllineage/trace/{tableName}` | 指定表的溯源上游 |
| | GET | `/api/v1/sqllineage/trace/{tableName}/{column}` | 指定列的溯源上游 |
| **数据源** | GET | `/api/v1/datasources` | 数据源列表 |
| | POST | `/api/v1/datasources` | 新增数据源 |
| | PUT | `/api/v1/datasources/{id}` | 更新数据源 |
| | DELETE | `/api/v1/datasources/{id}` | 删除数据源 |
| | POST | `/api/v1/datasources/{id}/sync` | 同步元数据 |
| **元数据** | GET | `/api/v1/metadata/tables` | 查询已同步的表元数据 |
| | GET | `/api/v1/metadata/tables/{tableName}` | 查询表详情 |
| | GET | `/api/v1/metadata/search` | 模糊搜索表/列 |
| **批量导入** | POST | `/api/v1/integration/excel-lineage` | Excel 导入分析 |
| | POST | `/api/v1/integration/json-lineage` | JSON 导入分析 |
| | POST | `/api/v1/integration/sql-file` | SQL 文件导入分析 |
| | GET | `/api/v1/integration/tasks/{taskId}` | 查询导入任务状态 |
| **AI 对话** | POST | `/api/v1/chat/analyze` | 基于分析的 AI 对话 |
| | POST | `/api/v1/chat/explain` | SQL 语义解释 |
| **系统** | GET | `/api/v1/system/flow-nodes` | 流程节点状态 |
| | GET | `/api/v1/system/thread-pool` | 线程池监控 |
| | GET | `/api/v1/system/errors` | 错误日志 |
| | POST | `/api/v1/system/errors/{id}/retry` | 重试错误 |
| | GET | `/api/v1/system/stats` | 系统统计概览 |

### 11.2 核心请求/响应格式

```json
// POST /api/v1/sqllineage/analyze
// Request
{
  "sqlText": "INSERT INTO dwd.orders SELECT * FROM ods.orders",
  "mode": "HYBRID",          // AI_ONLY | PARSER_ONLY | HYBRID
  "datasourceId": 1,         // 可选，关联的数据源（提供 schema 消歧）
  "enableAiEnhance": true    // 是否启用 AI 增强
}

// Response
{
  "code": 200,
  "data": {
    "id": 12345,
    "originalSql": "INSERT INTO dwd.orders SELECT * FROM ods.orders",
    "summary": "从 ods.orders 表复制数据到 dwd.orders",
    "sqlType": "DML",
    "analyzeMode": "HYBRID",
    "confidence": "HYBRID",
    "parseSource": "hybrid",
    "sourceTables": [
      { "id": 1, "tableName": "ods.orders", "alias": "", "type": "table",
        "schemaName": "ods", "columns": "id,order_date,amount,status",
        "datasourceId": 1 }
    ],
    "targetTables": [
      { "id": 2, "tableName": "dwd.orders", "alias": "", "type": "table",
        "schemaName": "dwd", "columns": "id,order_date,amount,status",
        "datasourceId": 1 }
    ],
    "relations": [
      { "sourceTable": "ods.orders", "sourceColumn": "id",
        "targetTable": "dwd.orders", "targetColumn": "id",
        "relationType": "insert", "confidence": "HYBRID",
        "parseSource": "hybrid" }
    ],
    "parserRawJson": "...",   // 传统解析器原始输出
    "aiRawResponse": "...",   // AI 原始响应
    "createdAt": "2026-06-18T10:32:00"
  }
}
```

### 11.3 影响分析 API 响应

```json
// GET /api/v1/sqllineage/impact/orders
{
  "code": 200,
  "data": {
    "target": { "table": "ods.orders", "type": "source" },
    "directDownstream": [
      { "table": "dwd.orders", "relationType": "INSERT",
        "columns": ["id", "order_date", "amount"],
        "confidence": "HYBRID" }
    ],
    "indirectDownstream": [
      { "table": "dws.daily_summary", "relationType": "CTAS",
        "columns": ["total_revenue", "order_count"],
        "distance": 2, "confidence": "PARSER_HIGH" }
    ],
    "totalAffectedTables": 3,
    "totalAffectedColumns": 12,
    "graphJson": { "nodes": [...], "edges": [...] }  // D3.js 可渲染的图数据
  }
}
```

---

## 12. 部署架构

### 12.1 整体部署架构

```mermaid
flowchart TD
    subgraph Client[客户端]
        Browser[浏览器]
        CLI[CLI/SDK]
    end
    
    subgraph LB[负载均衡]
        Nginx[Nginx]
    end
    
    subgraph App[应用服务]
        API[Spring Boot API<br/>8080]
        Chat[AI Chat<br/>8080]
    end
    
    subgraph Sidecar[解析服务]
        Parser[SQLGlot Sidecar<br/>Python 8000]
    end
    
    subgraph AI[AI服务]
        DeepSeek[DeepSeek API]
    end
    
    subgraph MQ[消息队列]
        RocketMQ[RocketMQ<br/>9876]
    end
    
    subgraph Cache[缓存]
        Redis[Redis<br/>6379]
    end
    
    subgraph DB[数据存储]
        PostgreSQL[PostgreSQL<br/>5432]
    end
    
    subgraph Monitor[监控]
        Prometheus[Prometheus]
        Grafana[Grafana]
    end
    
    Client --> Nginx
    Nginx --> App
    App --> Parser
    App --> DeepSeek
    App --> MQ
    App --> Cache
    App --> DB
    MQ --> App
    App --> Monitor
```

### 12.2 Docker Compose 配置

```yaml
version: '3.8'
services:
  # 主应用
  sql-lineage-server:
    build: ./sql-lineage-server
    ports:
      - "8080:8080"
    environment:
      - SPRING_PROFILES_ACTIVE=prod
      - DB_URL=jdbc:postgresql://postgres:5432/sql_lineage
      - DB_USER=lineage
      - DB_PASSWORD=${DB_PASSWORD}
      - REDIS_HOST=redis
      - ROCKETMQ_NAMESRV=rocketmq:9876
      - AI_API_KEY=${DEEPSEEK_API_KEY}
    depends_on:
      - postgres
      - redis
      - rocketmq
      - sqlglot-parser

  # SQLGlot 解析 Sidecar
  sqlglot-parser:
    build: ./sqlglot-parser
    ports:
      - "8000:8000"
    environment:
      - PARSER_THREADS=4
      - CACHE_ENABLED=true

  # 前端
  sql-lineage-web:
    build: ./sql-lineage-web
    ports:
      - "80:80"
    depends_on:
      - sql-lineage-server

  # 基础设施
  postgres:
    image: postgres:16
    environment:
      POSTGRES_DB: sql_lineage
      POSTGRES_USER: lineage
      POSTGRES_PASSWORD: ${DB_PASSWORD}
    volumes:
      - postgres_data:/var/lib/postgresql/data

  redis:
    image: redis:7-alpine
    ports:
      - "6379:6379"

  rocketmq:
    image: apache/rocketmq:5.3.0
    # ... RocketMQ 配置

volumes:
  postgres_data:
```

### 12.3 应用内部架构

```
┌──────────────────────────────────────────────────────────────┐
│  Interfaces Layer                                            │
│  ┌─────────┐ ┌──────────┐ ┌──────────┐ ┌───────────────┐   │
│  │ REST    │ │ WebSocket│ │  SDK     │ │  Schedule     │   │
│  │Controller│ │ Handler  │ │  API     │ │  Tasks        │   │
│  └────┬────┘ └────┬─────┘ └────┬─────┘ └──────┬────────┘   │
├───────┴────────────┴────────────┴──────────────┴────────────┤
│  Application Layer                                          │
│  ┌──────────────────────────────────────────────────────┐   │
│  │  LineageOrchestratorService  (Spring AI Graph 编排)   │   │
│  │  ┌────────┐ ┌─────────┐ ┌─────────┐ ┌──────────┐   │   │
│  │  │AI      │ │Parser   │ │Fusion   │ │Chat      │   │   │
│  │  │Service │ │Service  │ │Engine   │ │Service   │   │   │
│  │  └────────┘ └─────────┘ └─────────┘ └──────────┘   │   │
│  └──────────────────────────────────────────────────────┘   │
├──────────────────────────────────────────────────────────────┤
│  Domain Layer                                                │
│  ┌──────────┐ ┌──────────┐ ┌──────────┐ ┌───────────────┐  │
│  │Lineage   │ │Impact    │ │Metadata  │ │Analysis       │  │
│  │Model     │ │Analysis  │ │Model     │ │Event          │  │
│  └──────────┘ └──────────┘ └──────────┘ └───────────────┘  │
├──────────────────────────────────────────────────────────────┤
│  Infrastructure Layer                                        │
│  ┌─────────┐ ┌────────┐ ┌────────┐ ┌────────┐ ┌────────┐  │
│  │MyBatis+ │ │Redis   │ │RocketMQ│ │AI      │ │SQLGlot │  │
│  │Postgres │ │Client  │ │Client  │ │Client  │ │Client  │  │
│  └─────────┘ └────────┘ └────────┘ └────────┘ └────────┘  │
└──────────────────────────────────────────────────────────────┘
```

---

## 13. 演进路线图

### 13.1 分阶段实施计划

```mermaid
gantt
    title SQL血缘分析平台演进路线
    dateFormat  YYYY-MM
    axisFormat  %Y-%m
    
    section 第一阶段（V1.0 基础混合）
    混合引擎架构设计与开发          :2026-07, 2M
    SQLGlot/JSqlParser 集成         :2026-07, 1M
    结果融合引擎                    :2026-08, 1M
    置信度评分体系                  :2026-08, 0.5M
    数据源管理（基础版）             :2026-08, 0.5M
    
    section 第二阶段（V1.5 增强混合）
    影响分析/溯源分析               :2026-09, 1M
    AI 增强提示优化                  :2026-09, 1M
    批量导入增强（SQL文件/Git）      :2026-10, 1M
    元数据自动同步                  :2026-10, 0.5M
    
    section 第三阶段（V2.0 企业级）
    SQLGlot Sidecar 模式切换        :2026-11, 1M
    存储过程解析                    :2026-11, 1M
    dbt/Jinja 模板展开              :2026-12, 1M
    审计报告导出                    :2026-12, 0.5M
    SDK 发布                       :2026-12, 0.5M
    
    section 第四阶段（V2.5 智能化）
    智能表识别与自动建模            :2027-01, 1M
    MCP Server/NL2SQL 集成         :2027-01, 1M
    实时血缘追踪（CDC）              :2027-02, 1M
    AI Agent 自动修复解析错误       :2027-02, 1M
```

### 13.2 第一阶段（V1.0）详细任务

**目标**：完成混合解析引擎基础建设，传统解析器上线，与 AI 通道并行工作。

| 任务 | 优先级 | 预估人日 |
|------|--------|---------|
| 集成 JSqlParser 作为初始解析器 | P0 | 3 |
| 设计血缘规则引擎接口（LineageRule SPI） | P0 | 2 |
| 实现核心规则（Select/Insert/Create/CTE） | P0 | 5 |
| Schema 感知消歧模块 | P0 | 3 |
| 结果融合引擎（对比+冲突检测+置信度） | P0 | 4 |
| 置信度数据模型扩展 | P0 | 1 |
| 数据源管理 CRUD + 元数据同步 | P1 | 3 |
| 工作台页面 + 分析列表优化 | P1 | 3 |
| 分析详情页置信度展示 | P1 | 1 |
| 单元测试 + 集成测试 | P0 | 3 |

### 13.3 第二阶段（V1.5）详细任务

**目标**：完善影响分析/溯源分析能力，AI 增强优化，批量导入增强。

| 任务 | 优先级 | 预估人日 |
|------|--------|---------|
| 影响分析算法（BFS/DFS 下游遍历） | P0 | 4 |
| 溯源分析算法（上游遍历） | P0 | 3 |
| 影响分析/溯源分析页面 | P0 | 3 |
| AI 提示词优化（Few-shot 增强） | P0 | 2 |
| AI 自验证循环（生成 → 验证 → 修正） | P1 | 3 |
| SQL 文件批量导入界面 | P1 | 2 |
| Git 仓库集成（扫描 .sql 文件） | P2 | 3 |
| 元数据定时同步调度 | P1 | 2 |

### 13.4 关键技术决策记录

| 决策 | 选项 | 选择 | 理由 |
|------|------|------|------|
| 传统解析器 | JSqlParser / SQLGlot | 先 JSqlParser，后迁移 SQLGlot | JSqlParser 纯 Java 零额外依赖，快速上线；SQLGlot 方言支持更广，但需 Python Sidecar |
| 模板展开 | AI 处理 / 自定义解析器 | AI 处理 | dbt/Jinja 语法多变，AI 通用性更强 |
| 存储过程 | 完整解析 / 仅提取内部 SQL | 仅提取内部 SQL | 完整解析复杂度高，提取关键 SQL 满足大部分需求 |
| 置信度体系 | 简单 3 级 / 详细 7 级 | 详细 7 级 | 满足审计要求，区分度更高 |
| Sidecar 通信 | REST / gRPC | REST | 开发成本低，后续可切换到 gRPC |

---

## 附录

### A. 现有项目代码结构映射

```
sql-lineage/
├── sql-lineage-server/       ← Java 后端（DDD 分层）
│   └── src/main/java/com/wateryes/sqllineage/
│       ├── application/      ← 应用层（新增长度 2-3x）
│       │   ├── lineage/      ← 血缘分析编排（已有 StateGraph）
│       │   │   ├── graph/    ← Graph 定义 + 节点
│       │   │   └── port/     ← 出站接口
│       │   ├── integration/  ← 批量导入（Excel/JSON）
│       │   ├── ai/           ← AI 对话服务（已有）
│       │   ├── parser/       ← [新] 传统解析器服务
│       │   ├── fusion/       ← [新] 结果融合引擎
│       │   ├── datasource/   ← [新] 数据源管理
│       │   └── metadata/     ← 元数据管理（已有）
│       ├── domain/           ← 领域层
│       │   ├── lineage/      ← 血缘领域模型
│       │   ├── excel/        ← Excel 领域模型
│       │   ├── json/         ← JSON 领域模型
│       │   └── datasource/   ← [新] 数据源领域模型
│       └── infrastructure/   ← 基础设施层
│           ├── persistence/  ← MyBatis Mapper/Entity
│           ├── mq/           ← RocketMQ
│           ├── redis/        ← [新] Redis 缓存
│           ├── parser/       ← [新] SQLGlot/JSqlParser 客户端
│           └── config/       ← Spring 配置

├── sql-lineage-web/          ← Vue 前端
│   └── src/
│       ├── views/            ← 页面（新增 6+ 个页面）
│       ├── components/       ← 组件（LineageGraph 等）
│       └── api/              ← API 调用
```

### B. 参考文献

1. DataHub SQL Parsing - https://datahub.com/blog/extracting-column-level-lineage-from-sql/
2. SQLLineage Architecture - https://sqllineage.readthedocs.io/
3. General SQL Parser Documentation - https://docs.sqlparser.com/
4. Spring AI Alibaba Graph - https://java2ai.com/en/
5. LineageX: Column-Level Lineage - https://arxiv.org/html/2505.23133
6. LLM-Based Data Lineage Parsing - https://www.mdpi.com/2079-9292/14/9/1762
7. Why AI Alone Cannot Replace Accurate Data Lineage - https://www.dpriver.com/blog/
