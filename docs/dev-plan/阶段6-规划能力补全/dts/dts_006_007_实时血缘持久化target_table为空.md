# DTS006-007：实时血缘持久化 target_table 为空

> **阶段**：阶段 6 — 规划能力补全  
> **状态**：已修复  
> **优先级**：P0 阻塞  
> **发现日期**：2026-06-20  
> **关联 US**：跨 US / 联调（实时 CDC 持久化）

## 1. 现象描述

MQ 消费线程持久化实时血缘失败：

```
null value in column "target_table" of relation "lineage_relation" violates not-null constraint
Failing row: source_table=dwd.fact_order, source_column=*, target_table=null, target_column=*, relation_type=SELECT
```

## 2. 复现步骤

1. 启动后端，开启实时血缘 MQ 消费  
2. 投递或触发 `SELECT * FROM dwd.fact_order` 类纯 SELECT SQL  
3. 观察 `ParserLineageAnalysisUseCase` 日志出现「实时血缘持久化失败」

## 3. 根因分析

1. `SelectRule` 对纯 SELECT 将 `targetTable` 设为 `null`，与 `lineage_relation.target_table NOT NULL` 冲突  
2. `SqlGlotSidecarClient` 对 JSON 中 `targetTable: null` 使用 `getOrDefault` 仍得到 `null`  
3. 持久化层未过滤缺少源/目标表名的关系

## 4. 修复方案

- **方案类型**：长期最优  
- `SelectRule`：纯 SELECT 改为自引用（`targetTable = sourceTable`），无法确定源表时跳过  
- 新增 `LineagePersistenceSupport`，持久化前过滤无效关系  
- `SqlGlotSidecarClient` 规范化 Sidecar 字段并跳过不可持久化关系  
- 统一应用于 `ParserLineageAnalysisUseCase`、`PersistResultNode`、`AiLineageAnalysisAdapter`

## 5. 涉及文件

- `SelectRule.java`
- `LineagePersistenceSupport.java`（新增）
- `ParserLineageAnalysisUseCase.java`
- `PersistResultNode.java`
- `AiLineageAnalysisAdapter.java`
- `SqlGlotSidecarClient.java`

## 6. 验证标准

- [x] `mvn compile` 通过  
- [x] `SelectRuleTest`、`SqlGlotSidecarClientTest` 通过  
- [ ] 实时 CDC 投递纯 SELECT SQL 不再报 `target_table` 约束错误

## 7. 修复记录

- 2026-06-20：规则层自引用 + 持久化层防御 + Sidecar 空值规范化
