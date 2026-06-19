---
name: fullstack-comment-standards
description: 企业级全栈开发注释规范，覆盖 Java / TypeScript / Vue / SQL 等语言。触发词：注释规范、Javadoc、代码注释、JSDoc、中文注释。
---

# 企业级全栈开发注释规范

本 skill 覆盖项目中 Java、TypeScript/JavaScript、Vue SFC、SQL、XML/YAML 等多种语言的注释要求, 开发时注释都要符合本 skill 要求。

## 何时应用

- 编写或修改 Java 类/接口/枚举/方法时
- 编写 TypeScript 接口、函数、Vue 组件时
- 编写 SQL 建表语句、复杂查询时
- 配置 XML/YAML 文件时
- 进行代码审查，检查注释质量时

## 通用原则

| 原则 | 说明 |
|------|------|
| **中文为主** | 注释一律使用简体中文，技术术语保留英文（如 DTO、SQL、REST） |
| **说 Why 不说 What** | 注释解释设计意图、约束原因、业务背景，而非重复代码逻辑 |
| **与代码同步** | 修改代码时必须同步更新相关注释，废弃注释立即删除 |
| **命名优先** | 能用自描述的命名表达时，不要写注释；命名表达不清时才加注释 |
| **适度注释** | 不写赘述性注释（如 `// 返回结果`），不写过期注释，不写注释掉的代码 |

## Java 注释规范

### 1. 类注释（Javadoc，强制）

每个 public 类必须写 Javadoc，说明类的用途。

```java
/**
 * SQL 血缘分析服务：接收 SQL 文本，调用 AI 模型分析表级/字段级数据流向
 */
public class SqlLineageService {
```

### 2. 接口方法注释（Javadoc，强制）

接口中每个方法必须有 Javadoc，说明功能、参数、返回值、异常。

```java
/**
 * 分析 SQL 血缘关系
 *
 * @param request 分析请求，包含 SQL 文本和可选上下文
 * @return 血缘分析结果，包含表节点列表和字段关系列表
 * @throws BusinessException 当 SQL 为空或解析失败时抛出
 */
SqlLineageResult analyzeLineage(SqlLineageRequest request);
```

> 实现类中对接口方法的覆写不再重复 Javadoc，除非有实现特有的说明。

### 3. 枚举注释（强制）

枚举类及每个枚举常量必须有中文注释。

```java
/**
 * SQL 类型枚举
 */
public enum SqlType {
    /** 数据定义语言：CREATE、ALTER、DROP */
    DDL,
    /** 数据操作语言：INSERT、UPDATE、DELETE */
    DML,
    /** 数据查询语言：SELECT */
    DQL
}
```

### 4. 字段注释（推荐）

public/protected 字段需要注释，private 字段按需。

```java
/** 状态码：200 表示成功，4xx 客户端错误，5xx 服务端错误 */
private int code;

/** 数据载荷 */
private T data;
```

### 5. 方法注释（推荐）

非接口实现的业务方法需写方法注释；private 工具方法可简写为单行注释。

```java
/**
 * 将 SQL 文本解析为抽象语法树
 *
 * @param sql 原始 SQL
 * @return AST 根节点
 */
private AstNode parseToAst(String sql) {
    // ...
}

// 工具方法：转义字符串中的单引号（private 方法简写）
private String escapeSingleQuote(String input) {
    return input.replace("'", "''");
}
```

### 6. 复杂逻辑内联注释（推荐）

仅当逻辑非显而易见时使用，解释"为什么这样做"而非"做了什么"。

```java
// 先创建基础目录，因为 Files.createTempDirectory 不会自动创建父目录
Files.createDirectories(baseDir);
return Files.createTempDirectory(baseDir, prefix);
```

## TypeScript / JavaScript 注释规范

### 1. 接口/类型注释（JSDoc）

```typescript
/** SQL 血缘分析请求参数 */
export interface LineageRequest {
  /** 原始 SQL 文本 */
  sqlText: string;
  /** 数据库方言，默认 postgresql */
  dialect?: string;
}
```

### 2. 函数注释

```typescript
/**
 * 解析 SQL 并提取表级血缘关系
 *
 * @param sql - 待分析的 SQL
 * @param dialect - 数据库方言
 * @returns 表节点列表
 */
function parseLineage(sql: string, dialect?: string): TableNode[]
```

### 3. 组件 Props 注释（Vue / React）

```typescript
/** 血缘关系图组件属性 */
interface LineageGraphProps {
  /** 节点列表 */
  nodes: TableNode[];
  /** 关系边列表 */
  edges: RelationEdge[];
  /** 是否展示字段级关系，默认 false */
  showFieldLevel?: boolean;
}
```

## Vue 单文件组件注释规范

### 1. SFC 结构注释

```vue
<!--
  血缘关系图组件
  功能：以 DAG 图形式展示 SQL 表级和字段级数据流向
-->
<template>
```

### 2. 模板中的关键区域注释

```vue
<template>
  <!-- 工具栏：包含缩放、布局切换等操作 -->
  <div class="toolbar">
    ...
  </div>

  <!-- 关系图主区域：使用 D3.js 渲染 -->
  <div ref="graphContainer" class="graph-container"></div>
</template>
```

### 3. emit / prop 注释

```typescript
const emit = defineEmits<{
  /** 节点点击事件，返回选中节点信息 */
  (e: 'node-click', node: TableNode): void;
}>();

const props = withDefaults(defineProps<LineageGraphProps>(), {
  showFieldLevel: false
});
```

## SQL 注释规范

### 1. 建表文件头注释

```sql
-- ============================================
-- 表名：lineage_analysis
-- 用途：存储每次 AI 分析的原始 SQL、摘要和原始响应
-- 数据库：PostgreSQL
-- 创建时间：2024-01-01
-- ============================================
```

### 2. 表注释（COMMENT 语法）

使用数据库方言提供的 `COMMENT` 语法为表添加元数据注释，方便 IDE、ORM 和数据字典工具自动识别表用途。

**MySQL / MariaDB（CREATE TABLE 尾部内联语法）：**

```sql
CREATE TABLE user_info (
    id       BIGINT UNSIGNED NOT NULL AUTO_INCREMENT,
    username VARCHAR(64)     NOT NULL,
    email    VARCHAR(128)    NOT NULL,
    PRIMARY KEY (id)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4
  COMMENT='用户表，存储系统用户信息';
```

> 注意：MySQL `COMMENT` 值中的单引号需转义：`COMMENT='用户''表'`

**PostgreSQL / Oracle（独立 COMMENT 语句）：**

```sql
COMMENT ON TABLE user_info IS '用户表，存储系统用户信息';
```

**SQL Server（扩展属性方式，SQL Server 2005+）：**

```sql
EXEC sys.sp_addextendedproperty
    @name       = N'MS_Description',
    @value      = N'用户表，存储系统用户信息',
    @level0type = N'SCHEMA', @level0name = N'dbo',
    @level1type = N'TABLE',  @level1name = N'user_info';
```

### 3. 列注释（COMMENT 语法 + 行内注释）

为新项目或自解释 DDL 优先使用方言 `COMMENT` 语法，让 ORM / 元数据服务可自动提取列描述。

**强制（本项目）**：每张表的**每一个字段**都必须有注释，禁止只写部分列。PostgreSQL 使用 `COMMENT ON COLUMN` 逐列覆盖；MySQL 使用列级内联 `COMMENT`。提交前自检：`COMMENT ON COLUMN` 条数 = 表字段数。

#### 方式一：建表时使用方言 COMMENT 语法（推荐，DDL 自解释）

**MySQL / MariaDB（列级内联语法，定义字段后直接写 COMMENT）：**

```sql
CREATE TABLE lineage_analysis (
    id           BIGINT UNSIGNED NOT NULL AUTO_INCREMENT COMMENT '主键 ID',
    original_sql TEXT             NOT NULL                COMMENT '原始 SQL 语句',
    summary      TEXT                                      COMMENT '血缘分析摘要',
    created_at   TIMESTAMP        DEFAULT CURRENT_TIMESTAMP COMMENT '创建时间',
    PRIMARY KEY (id)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4
  COMMENT='血缘分析记录表，存储每次 AI 分析的原始 SQL、摘要和原始响应';
```

**PostgreSQL（独立 COMMENT 语句，CREATE TABLE 之后逐条执行）：**

```sql
CREATE TABLE lineage_analysis (
    id           BIGSERIAL    PRIMARY KEY,
    original_sql TEXT         NOT NULL,
    summary      TEXT,
    created_at   TIMESTAMP    DEFAULT CURRENT_TIMESTAMP
);

COMMENT ON TABLE  lineage_analysis               IS '血缘分析记录表';
COMMENT ON COLUMN lineage_analysis.id             IS '主键 ID';
COMMENT ON COLUMN lineage_analysis.original_sql   IS '原始 SQL 语句';
COMMENT ON COLUMN lineage_analysis.summary        IS '血缘分析摘要';
COMMENT ON COLUMN lineage_analysis.created_at     IS '创建时间';
```

**Oracle（独立 COMMENT 语句，用法同 PostgreSQL）：**

```sql
COMMENT ON TABLE  lineage_analysis               IS '血缘分析记录表';
COMMENT ON COLUMN lineage_analysis.id             IS '主键 ID';
COMMENT ON COLUMN lineage_analysis.original_sql   IS '原始 SQL 语句';
```

**SQL Server（扩展属性方式）：**

```sql
-- 表注释
EXEC sys.sp_addextendedproperty
    @name       = N'MS_Description',
    @value      = N'血缘分析记录表',
    @level0type = N'SCHEMA', @level0name = N'dbo',
    @level1type = N'TABLE',  @level1name = N'lineage_analysis';

-- id 列注释
EXEC sys.sp_addextendedproperty
    @name       = N'MS_Description',
    @value      = N'主键 ID',
    @level0type = N'SCHEMA', @level0name = N'dbo',
    @level1type = N'TABLE',  @level1name = N'lineage_analysis',
    @level2type = N'COLUMN', @level2name = N'id';

-- original_sql 列注释
EXEC sys.sp_addextendedproperty
    @name       = N'MS_Description',
    @value      = N'原始 SQL 语句',
    @level0type = N'SCHEMA', @level0name = N'dbo',
    @level1type = N'TABLE',  @level1name = N'lineage_analysis',
    @level2type = N'COLUMN', @level2name = N'original_sql';
```

#### 方式二：行内短注释（跨方言通用，适用于管理工具导出或迁移脚本）

```sql
CREATE TABLE lineage_analysis (
    id           BIGSERIAL    PRIMARY KEY,  -- 主键 ID
    original_sql TEXT         NOT NULL,     -- 原始 SQL 语句
    summary      TEXT,                      -- 血缘分析摘要
    created_at   TIMESTAMP    DEFAULT CURRENT_TIMESTAMP  -- 创建时间
);
```

> **选择建议：** 新项目优先使用方言 `COMMENT` 语法（方式一），便于 ORM/数据字典自动提取；迁移脚本或数据库无关场景使用行内 `--` 注释（方式二）。

### 4. 索引和约束注释

```sql
-- 加速按 analysis_id 查询表节点
CREATE INDEX idx_lineage_table_node_analysis_id ON lineage_table_node(analysis_id);

-- 唯一约束：同一分析记录中表名不重复
CREATE UNIQUE INDEX uk_lineage_table_node_analysis_table ON lineage_table_node(analysis_id, table_name);
```

### 5. 复杂 SQL 注释

```sql
-- CTE：先计算每张表的总行数，再关联血缘关系表找出无下游依赖的表
WITH table_stats AS (
    SELECT table_name, COUNT(*) AS row_count
    FROM lineage_table_node
    GROUP BY table_name
)
SELECT *
FROM lineage_relation r
LEFT JOIN table_stats s ON r.source_table = s.table_name
WHERE s.table_name IS NULL;
```

## XML / YAML 注释规范

```xml
<!-- Mapper：LineageAnalysis 数据访问 -->
<mapper namespace="com.wateryes.persistence.LineageAnalysisMapper">
```

```yaml
# 数据源配置：主库使用 PostgreSQL
spring:
  datasource:
    url: jdbc:postgresql://localhost:5432/sql_lineage
```

## 错误写法示例（禁止）

```java
// ❌ 禁止：重复代码逻辑的注释
int result = a + b; // 将 a 和 b 相加

// ❌ 禁止：注释掉的代码
// private int oldField;

// ❌ 禁止：过期的未更新注释
// 当前这个方法已经改了，注释还说的旧逻辑

// ❌ 禁止：无意义的 Javadoc
/**
 * 设置名称
 */
public void setName(String name) { this.name = name; }
```

```typescript
// ❌ 禁止：英文注释（除非用户明确要求）
// This function parses SQL
function parseSql(sql: string) { }

// ❌ 禁止：无信息量的注释
// 增加
i++;
```

```sql
-- ❌ 禁止：无意义的行内列注释（与列名重复）
CREATE TABLE t (
    id INT PRIMARY KEY, -- id
    name VARCHAR(100)   -- name
);

-- ❌ 禁止：MySQL COMMENT 值为空或与列名相同
CREATE TABLE t (
    id   INT          COMMENT '',
    name VARCHAR(100) COMMENT 'name'
);

-- ❌ 禁止：PostgreSQL 缺少 COMMENT ON（有表有列但无元数据注释）
CREATE TABLE order_info (
    id          BIGSERIAL PRIMARY KEY,
    order_no    VARCHAR(64) NOT NULL,
    total_amount DECIMAL(12,2)
);
-- 缺少：COMMENT ON TABLE/COLUMN ... IS '...';

-- ❌ 禁止：COMMENT 内容过于简略无信息量
COMMENT ON COLUMN order_info.order_no IS '订单号';
-- 应为：'业务订单编号，格式 ORD-YYYYMMDD-XXXX'
```

## 提交前自查清单

- [ ] 所有 public 类、接口有 Javadoc
- [ ] 所有接口方法有 Javadoc（参数/返回值/异常）
- [ ] 枚举类和每个常量有中文注释
- [ ] 建表 SQL 有表 COMMENT（MySQL 内联 / PG `COMMENT ON TABLE` / SQL Server 扩展属性）
- [ ] 每个字段有列 COMMENT（方言语法或行内 `--` 注释），内容不与字段名重复
- [ ] COMMENT 内容具体有信息量，不写空串或简略描述
- [ ] 无注释掉的死代码
- [ ] 注释与代码逻辑一致
- [ ] 无赘述性注释（`// 返回结果` 等）
- [ ] 所有注释使用简体中文（技术术语可保留英文）

## Alibaba Java 规范对照

| 本规范项 | Alibaba 规范对应 |
|----------|-----------------|
| 类注释 Javadoc | 强制：类、public/protected 方法用 Javadoc |
| 接口方法 Javadoc | 强制：接口方法必须写 Javadoc |
| 枚举注释 | 强制：枚举及每个常量需中文注释 |
| 实现类不重复注释 | 强制：覆写不再重复注释 |
| 非接口方法注释 | 推荐：业务方法需写注释 |
| 注释与代码同步 | 强制：注释与代码同步更新 |
| 拒绝赘述注释 | 强制：能用命名表达清楚时不写注释 |
