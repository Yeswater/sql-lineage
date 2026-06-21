# SQL Lineage 项目 AI 能力全景评估与增强路线图

> **版本**：v1.1（实施依据已迁移至阶段 7）  
> **日期**：2026-06-21  
> **实施文档**：[`docs/dev-plan/阶段7-AI能力全面赋能/阶段7-AI能力全面赋能.md`](dev-plan/阶段7-AI能力全面赋能/阶段7-AI能力全面赋能.md)

---

## 文档说明

| 版本 | 变更 |
|------|------|
| v1.0 | 战略分析与 7 大增强方向初稿 |
| v1.1 | 对照代码评审修正；**本地环境约束**；剔除高算力方案；**US 拆分至阶段 7（us_7_01～us_7_10）** |

> **开发执行以阶段 7 阶段文档 + 各 US `需求设计文档.md` 为准**；本文保留背景、差距与方向映射，不再单独维护工期与评分预测。

---

## 一、环境约束（v1.1 新增，强制）

- 全部在**本机**运行：Docker Compose 中间件 + 宿主机 Java/Vue  
- **不做**：本地 GPU 微调/RLHF、LightGBM 训练、本地大 embedding 模型、独立 MLOps 集群  
- **可做**：DeepSeek API、PostgreSQL（可选 pgvector）、规则引擎、StateGraph 增强、MCP/Tool Calling  

---

## 二、项目 AI 现状（评审修正版）

### 2.1 已有能力（勿低估）

| 能力 | 说明 |
|------|------|
| StateGraph 混合分析 | 9 节点 DAG，非「单次 API 调用」可概括 |
| Fusion + Conflict | 7 档置信度 + 冲突检测 + US624 人工审核 |
| ContextMemoryService | 内存 KV 上下文（待 us_7_07 持久化） |
| analyze_mode | HYBRID / PARSER_ONLY / AI_ONLY（待 us_7_08 自动路由） |
| FlowNodeLogHelper | 结构化流程日志（待 us_7_09 Agent 视图） |
| AI 限流 | us_6_09 全路径治理 |

### 2.2 核心不足（仍成立）

1. MCP Tool **占位实现**，未接 Application 层  
2. Prompt **硬编码**，无版本与评测绑定  
3. **无 RAG**（仅有轻量内存记忆，无语义/历史检索）  
4. Chat **无 Tool Calling**，不能驱动影响/溯源  
5. **无 AI 质量度量**看板与基线脚本  
6. 字段级**可解释 UI** 未产品化  

### 2.3 模块评分（参考）

| AI 模块 | 评分 | 阶段 7 对应 US |
|---------|------|----------------|
| AI 血缘分析 | ⭐⭐⭐ | us_7_02、us_7_06、us_7_08 |
| AI 自动修复 | ⭐⭐⭐ | us_7_02、us_7_04（与 US624 人工审核策略一致） |
| AI Schema 推断 | ⭐⭐ | us_7_10 |
| AI 智能对话 | ⭐⭐⭐ | us_7_05 |
| MCP Server | ⭐⭐ | **us_7_01（P0）** |

---

## 三、增强方向与阶段 7 US 映射

原「7 大方向」在本地可落地前提下，映射如下（**剔除微调/RLHF/ML 分类器**）：

| 原方向 | 阶段 7 US | 本地可行说明 |
|--------|-----------|-------------|
| 1 多智能体协作 | us_7_09 | 基于现有 StateGraph 节点输出 Agent 摘要，非新 Orchestrator |
| 2 自学习闭环 | us_7_03 + us_7_06 | **评测 + few-shot**，非模型微调 |
| 3 RAG 增强 | us_7_06、us_7_07 | pgvector 或 sql_md5 降级 |
| 4 NL 交互血缘 | us_7_05 | Chat Tool Calling |
| 5 可解释 AI | us_7_04、us_7_09 | 规则生成说明，非二次 LLM |
| 6 智能成本调度 | us_7_08 | **规则**复杂度路由，非 LightGBM |
| 7 AI 质量仪表盘 | us_7_03 | PG 聚合 + 淘宝评测脚本 |

### 3.1 明确不做（v1.0 中已移除或降级）

- 模型微调 / RLHF / 「100 次修正后 92%」类承诺  
- 比赛总分 93 分预测（改为 G-7.x 可度量指标，见阶段 7 文档 §7）  
- Multi-Agent 独立新架构推倒 StateGraph  

---

## 四、推荐实施顺序（= 阶段 7 排期）

```
P0 → us_7_01 MCP 实装 | us_7_02 Prompt 外置 | us_7_03 评测看板
P1 → us_7_04 可解释 UI | us_7_05 Chat Tool | us_7_06 RAG
P2 → us_7_07 记忆持久化 | us_7_08 规则路由 | us_7_09 Agent 可视化
P3 → us_7_10 Schema 校验
```

详见：[阶段7-AI能力全面赋能.md](dev-plan/阶段7-AI能力全面赋能/阶段7-AI能力全面赋能.md)

---

## 五、成功指标（替代 v1.0 评分预测）

| 指标 | 说明 |
|------|------|
| MCP 业务成功率 | 4 工具返回真实结果 |
| 淘宝场景 CONFLICT 率 | us_7_03 建基线，RAG/Prompt 后对比 |
| 人工采纳率 | 从 audit log 统计 |
| AI P95 延迟 | 日志/Prometheus |
| Prompt 可版本回滚 | us_7_02 |

---

## 六、附录：AI 相关类索引（2026-06-21）

| 分类 | 路径 |
|------|------|
| AI 调用 | `AiApiCallHelper.java`、`SpringAiConfig.java` |
| 图节点 AI | `AiAnalyzeNode.java`、`FusionResultNode.java` |
| 适配器 | `AiLineageAnalysisAdapter.java`、`AutoFixAdapter.java`、`AiSuggestionAdapter.java` |
| 冲突审核 | `AutoFixUseCase.java`、`ConflictReviewSupport.java` |
| 对话 | `LineageChatService.java`、`AIChatWidget.vue` |
| MCP | `McpToolService.java`（**待 us_7_01**） |
| 上下文记忆 | `ContextMemoryService.java`（**待 us_7_07**） |
| 前端审核 | `LineageAuditDetail.vue`、`ConflictSideResultPanel.vue` |
| Prompt 位置（待外置） | `AiAnalyzeNode`、`AutoFixAdapter`、`AiSuggestionAdapter`、`LineageChatService` |

---

## 七、与阶段 4 / 阶段 6 关系

- **阶段 4**「智能化演进」：Schema/MCP/实时/AutoFix **界面与骨架**已部分落地  
- **阶段 6**：限流（us_6_09）、冲突审核（us_6_20/24）为本阶段前置  
- **阶段 7**：AI **深度赋能**专阶段，不重复立项阶段 4 已关闭项  

---

*战略分析 v1.0 原文中的架构图与 Demo 场景描述仍具参考价值，实施细节以阶段 7 US 为准。*
