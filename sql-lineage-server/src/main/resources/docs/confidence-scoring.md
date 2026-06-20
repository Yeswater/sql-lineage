# 置信度与解析来源说明

> 本文描述 SQL 血缘分析平台中 **整体置信度**、**关系级置信度** 与 **解析来源（parseSource）** 的含义、打分规则及前端展示约定。

## 1. 两个维度

| 维度 | 字段 | 含义 |
|------|------|------|
| 可靠程度 | `confidence` | 七档枚举，表示该分析/关系有多可信 |
| 解析来源 | `parseSource` | 结果主要来自哪条链路：`parser` / `ai` / `hybrid` |

二者组合理解，例如：`confidence=PARSER_HIGH` 且 `parseSource=parser` 表示「由传统解析引擎产出、且有 schema 支撑的高置信关系」。

## 2. 七档置信度定义

| 枚举 | 展示名 | 色系 | 何时出现 |
|------|--------|------|----------|
| `HYBRID` | 混合·一致 | 紫色 | 解析器与 AI 均成功，且字段映射无冲突 |
| `PARSER_HIGH` | 引擎·高 | 深蓝 | 仅解析器成功，且有 schema / 元数据消歧 |
| `PARSER_MEDIUM` | 引擎·中 | 浅蓝 | 仅解析器成功，但存在歧义（如 `SELECT *` 无 schema） |
| `AI_HIGH` | AI·高 | 深绿 | AI 多轮验证一致（预留档位） |
| `AI_MEDIUM` | AI·中 | 浅绿 | AI 单次分析成功，或 AI 补充的关系 |
| `AI_LOW` | AI·低 | 橙色 | AI 有结果但伴随不确定/警告 |
| `CONFLICT` | 冲突·待审 | 红色 | 解析器与 AI 对同一映射给出不一致结论 |

> **注意**：AI 自动修复建议中的 `confidence: 85`（0–100 整数）是**修复建议分**，与上述血缘七档枚举**不是同一套语义**。

## 3. 整体置信度打分（融合引擎）

融合引擎 `LineageFusionEngine.score()` 按下列条件决策**分析级**置信度：

```text
parserOk && aiOk && noConflict  → HYBRID
parserOk && aiOk && 有冲突      → CONFLICT
parserOk && hasSchema           → PARSER_HIGH
parserOk && !hasSchema          → PARSER_MEDIUM
aiOk                            → AI_MEDIUM
否则                            → AI_LOW
```

`parseSource` 判定：

| 条件 | parseSource |
|------|-------------|
| parser + ai 且无冲突 | `hybrid` |
| 仅 parser | `parser` |
| 仅 ai | `ai` |
| parser + ai 但有冲突 | `hybrid`（整体标记 CONFLICT） |

## 4. 关系级置信度（逐条字段映射）

融合后每条 `lineage_relation` 由 `LineageConfidenceSupport.annotateFusionRelations()` 单独标注：

| 整体档位 | 关系是否在 parser | 关系是否在 AI | 关系级结果 |
|----------|-------------------|---------------|------------|
| CONFLICT | 两边都有且映射不一致 | — | CONFLICT |
| CONFLICT | 仅 AI | — | AI_MEDIUM |
| CONFLICT | 仅 parser | — | PARSER_HIGH / PARSER_MEDIUM（看 hasSchema） |
| HYBRID | 两边都有 | — | HYBRID |
| HYBRID | 仅 AI | — | AI_MEDIUM |
| HYBRID | 仅 parser | — | PARSER_HIGH / PARSER_MEDIUM |
| AI_* | — | — | 继承整体 AI 档位 |
| 其他 | 在 parser | — | PARSER_HIGH / PARSER_MEDIUM |
| 其他 | 不在 parser | — | AI_MEDIUM |

Sidecar 返回的 `SQLGLOT_HIGH` / `SQLGLOT_MEDIUM` 映射为 `PARSER_HIGH` / `PARSER_MEDIUM`。

## 5. 前端展示约定

### 5.1 列表 / 详情表格

- 使用 Tag 展示 `confidenceLabel(confidence)`，颜色来自 `confidenceColor(confidence)`。
- 关系表可同时展示 `parseSourceLabel(parseSource)` 列。

### 5.2 血缘图谱（G6）

- **分析详情 / 实时血缘**：边 `stroke` = 关系 `confidence` 对应颜色；线宽：高档 2px、中档 1.5px、低档/冲突 1.2px。
- **血缘浏览**：按上下游方向着色（无关系级 confidence 数据），图例仅展示方向语义。
- 图例区展示七档色块 + 节点类型说明。

### 5.3 配色 token（与 `shared/constants.ts` 一致）

```javascript
HYBRID:        '#673ab7'  // 混合·一致
PARSER_HIGH:   '#1565c0'  // 引擎·高
PARSER_MEDIUM: '#42a5f5'  // 引擎·中
AI_HIGH:       '#2e7d32'  // AI·高
AI_MEDIUM:     '#66bb6a'  // AI·中
AI_LOW:        '#ff9800'  // AI·低
CONFLICT:      '#e53935'  // 冲突·待审
```

## 6. 参考代码

- 枚举：`ConfidenceLevel.java`
- 融合打分：`LineageFusionEngine.java`
- 关系标注：`LineageConfidenceSupport.java`
- 前端映射：`sql-lineage-web/src/shared/constants.ts`
