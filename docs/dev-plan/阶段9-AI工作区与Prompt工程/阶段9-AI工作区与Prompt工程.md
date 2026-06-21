# 阶段 9：AI 工作区与 Prompt 工程

> 版本：v1.0  
> 日期：2026-06-21  
> 状态：待实施  
> 前置依赖：阶段 7（AI 引擎 / RAG / Chat Tool / Prompt Registry）、阶段 8（会话持久化 / Grafana 运维 / 设置中心 Hub）

---

## 1. 背景

阶段 7 已完成 **MCP 实装、Prompt 外置（只读）、Chat Tool、RAG、StateGraph Agent 摘要、质量看板** 等后端能力，但产品形态仍分散：

- 首页工作台为统计卡片 + 重复入口，AI 对话为全局悬浮窗；
- Prompt 无法在 UI 内编辑、无版本历史与评测闭环；
- 设计文档 §6.2.5 多项 AI 能力（SQL 解释、影响解读、对比分析等）**未产品化**；
- 血缘图谱、冲突审核、导入、运维、实时血缘等页面 **未统一接入 Agent 工作区**。

本阶段目标：以 **Cursor Agent 风格 AI 工作区** 为默认首页，建立 **Prompt 工程** 体系，并按场景将存量 AI 能力 **Tool 化 + 可视化** 到工作区与各业务页。

---

## 2. 环境约束（继承阶段 7）

| 约束 | 说明 |
|------|------|
| 运行环境 | 本机 Docker 中间件 + 宿主机 Java/Vue |
| 禁止 | 模型微调 / RLHF / 本地大 embedding 训练 / 独立 MLOps |
| 模型 | DeepSeek API + `AiModelRouter` 多模型；可选 pgvector |
| US 文档 | `us/us_9_xx_*/需求设计文档.md`（开发+测试合一） |

---

## 3. 能力全景：新增 vs 存量 AI 优化

### 3.1 阶段 9 **新增**产品能力

| 能力 | US | 说明 |
|------|-----|------|
| AI 工作区（三段式） | 903~907 | 登录默认 landing；替代 Dashboard |
| Prompt 在线编辑 / 历史 / 评测 | 909~912 | 补齐 US702「编辑二期」 |
| 对话 SSE 流式 | 913 | 复用 `useStreamChat` |
| Agent 场景模式 | 914 | 问答 / 分析 / 影响 / 审核 / 建模 |
| SQL 解释与优化建议 | 915 | 设计文档 §6.2.5 |
| 影响/溯源 AI 叙事 | 916 | 血缘图谱页 |
| 冲突审核 Copilot | 917 | AutoFix + 审核 |
| 分析结果对比解读 | 918 | 两次分析 diff |
| 导入 AI 预检 | 919 | 批量导入前 |
| 运维/流程 AI 诊断 | 920 | 错误日志 + 流程失败 |
| 实时血缘 AI 洞察 | 921 | 异常 SQL 聚类说明 |
| RAG / Few-shot 治理 UI | 922 | pgvector + 审核入池 |
| MCP / 外部 Agent 面板 | 923 | Tool 清单与调用日志 |

### 3.2 存量模块 **AI 优化**映射

| 模块 / 页面 | 现状 | 阶段 9 优化 | US |
|-------------|------|-------------|-----|
| 工作台 Dashboard | 统计+快速分析+最近列表 | **拆除**；能力迁移 | 901、902 |
| `AIChatWidget` 悬浮窗 | 全局浮动 | 工作区全屏；其他页保留 | 903、904 |
| `SettingsAi` 质量看板 | 只读指标 | 与 Prompt 评测闭环联动 | 912 |
| `LineageChatService` | 同步 JSON 回复 | SSE + toolCalls 结构 | 913、905 |
| 血缘图谱 / 浏览 | Tool 可查，无叙事 | 「AI 解读上下游」 | 916 |
| 冲突审核 / AutoFix | 面板分散 | Copilot + 工作区 Tool | 917 |
| 分析详情 | 可解释 UI（US704） | 对比解读 + 工作区 @分析 | 918 |
| 统一导入对话框 | 无 AI 预检 | 方言/复杂度/重复提示 | 919 |
| 运维中心 | Grafana 基础设施 | **业务 Stat** 迁入 | 902 |
| 流程跟踪 | agentView 日志 | 失败一键 AI 摘要 | 907、920 |
| 实时血缘 | 列表+图 | 异常模式 NL 摘要 | 921 |
| `LineageRagService` | 后端 md5/Jaccard 降级 | pgvector 可选 + 管理 UI | 922 |
| MCP 配置页 | 开关 | 工作区 Tool 面板 + 调用统计 | 923 |
| Prompt Registry | DB 只读 | 工程台 + 历史 + 评测 | 909~912 |

### 3.3 明确不做（本阶段）

- 模型微调 / RLHF / Auto-Prompt 搜索  
- 独立 `/chat` 全页（合并进工作区）  
- Git 仓库 SQL 采集（设计文档有，无 US，留阶段 10）  
- NL2SQL 写库（安全边界外，仅只读 Tool）

---

## 4. US 一览与依赖

```mermaid
flowchart TB
  subgraph M1["M1 基础"]
    U901[901 首页让位]
    U902[902 运维统计]
    U903[903 工作区骨架]
    U909[909 Prompt API]
  end
  subgraph M2["M2 对话+Prompt UI"]
    U904[904 会话对话]
    U905[905 Tool卡片]
    U910[910 Prompt工程台]
    U913[913 SSE流式]
  end
  subgraph M3["M3 Agent干活"]
    U906[906 Composer]
    U907[907 流程Agent]
    U911[911 Prompt历史]
    U914[914 场景模式]
    U915[915 SQL解释]
  end
  subgraph M4["M4 场景AI"]
    U912[912 Prompt评测]
    U916[916 影响叙事]
    U917[917 审核Copilot]
    U918[918 对比解读]
    U919[919 导入助手]
  end
  subgraph M5["M5 收尾"]
    U920[920 运维诊断]
    U921[921 实时洞察]
    U922[922 RAG治理]
    U923[923 MCP面板]
    U908[908 收尾]
  end
  U901 --> U903
  U902 --> U903
  U903 --> U904
  U909 --> U910
  U904 --> U905
  U904 --> U913
  U905 --> U906
  U906 --> U907
  U910 --> U911
  U911 --> U912
  U904 --> U914
  U914 --> U915
  U914 --> U916
  U914 --> U917
  U905 --> U918
  U906 --> U919
  U907 --> U920
  U916 --> U908
  U912 --> U908
  U922 --> U908
  U923 --> U908
```

| US | 目录 | 优先级 | 状态 | 摘要 |
|----|------|--------|------|------|
| us_9_01 | [需求设计文档](us/us_9_01_阶段启动与首页让位/需求设计文档.md) | P0 | 待实施 | 登记阶段 9；Dashboard 拆除；侧栏改名 AI 工作区 |
| us_9_02 | [需求设计文档](us/us_9_02_业务统计迁入运维监控/需求设计文档.md) | P0 | 待实施 | Micrometer + 扩展 Grafana；运维可见业务 Stat |
| us_9_03 | [需求设计文档](us/us_9_03_AI工作区三段式骨架/需求设计文档.md) | P0 | 待实施 | Cursor 式三栏；工作区隐藏悬浮窗 |
| us_9_04 | [需求设计文档](us/us_9_04_会话与内嵌对话/需求设计文档.md) | P0 | 已完成 | 会话列表 + 内嵌 Chat（替代工作区浮窗） |
| us_9_05 | [需求设计文档](us/us_9_05_Tool调用可视化/需求设计文档.md) | P1 | 已完成 | Tool 调用卡片 + 跳转血缘/运维 |
| us_9_06 | [需求设计文档](us/us_9_06_Composer与任务型Agent/需求设计文档.md) | P1 | 待实施 | Composer、@上下文、提交分析任务 |
| us_9_07 | [需求设计文档](us/us_9_07_流程跟踪右栏/需求设计文档.md) | P1 | 待实施 | 右栏流程节点；Composer 任务 pin |
| us_9_08 | [需求设计文档](us/us_9_08_工作区收尾与导航规范/需求设计文档.md) | P2 | 待实施 | 设计文档、集成测试、navigation/ali-ux 规则 |
| us_9_09 | [需求设计文档](us/us_9_09_Prompt读写API/需求设计文档.md) | P0 | 待实施 | PUT Prompt + invalidateCache |
| us_9_10 | [需求设计文档](us/us_9_10_Prompt工程台UI/需求设计文档.md) | P1 | 已完成 | 设置中心 Prompt 编辑器 |
| us_9_11 | [需求设计文档](us/us_9_11_Prompt版本历史/需求设计文档.md) | P1 | 待实施 | prompt_template_history + diff/回滚 |
| us_9_12 | [需求设计文档](us/us_9_12_Prompt评测闭环/需求设计文档.md) | P2 | 待实施 | UI 触发基线 + 版本对比 |
| us_9_13 | [需求设计文档](us/us_9_13_Chat_SSE流式输出/需求设计文档.md) | P1 | 已完成 | SSE 流式 + 结构化 message VO |
| us_9_14 | [需求设计文档](us/us_9_14_场景模式与快捷指令/需求设计文档.md) | P1 | 待实施 | 场景枚举 + `/` 快捷指令 + Prompt 路由 |
| us_9_15 | [需求设计文档](us/us_9_15_SQL解释与优化建议/需求设计文档.md) | P1 | 待实施 | explainSql / suggestOptimize Tool |
| us_9_16 | [需求设计文档](us/us_9_16_影响溯源叙事/需求设计文档.md) | P2 | 待实施 | 血缘图谱「AI 影响报告」 |
| us_9_17 | [需求设计文档](us/us_9_17_审核Copilot/需求设计文档.md) | P2 | 待实施 | 审核页冲突摘要 + 建议 |
| us_9_18 | [需求设计文档](us/us_9_18_分析对比AI解读/需求设计文档.md) | P2 | 待实施 | 双分析 diff NL 摘要 |
| us_9_19 | [需求设计文档](us/us_9_19_导入预检助手/需求设计文档.md) | P2 | 待实施 | 导入前方言/复杂度预检 |
| us_9_20 | [需求设计文档](us/us_9_20_运维与流程AI诊断/需求设计文档.md) | P2 | 待实施 | 错误日志/流程失败 AI 诊断 |
| us_9_21 | [需求设计文档](us/us_9_21_实时血缘洞察/需求设计文档.md) | P3 | 待实施 | 上下文 Insight 卡片 |
| us_9_22 | [需求设计文档](us/us_9_22_RAG与Fewshot治理UI/需求设计文档.md) | P2 | 待实施 | 知识片段 CRUD + 召回测试 |
| us_9_23 | [需求设计文档](us/us_9_23_MCP与工作区工具面板/需求设计文档.md) | P2 | 待实施 | Tool manifest + 工作区工具 Tab |

---

## 5. 里程碑与验证

| 里程碑 | US | 验收概要 |
|--------|-----|----------|
| **M1 首页换代** | 901, 902, 903, 909 | 登录进工作区壳；运维有业务 Stat；Prompt API 可用 |
| **M2 能对话** | 904, 905, 910, 913 | 工作区完整 Chat；Tool 卡片；Prompt 可编辑；SSE |
| **M3 能干活** | 906, 907, 911, 914, 915 | Composer 提交分析；流程右栏；场景模式；SQL 解释 |
| **M4 场景 AI** | 912, 916~919 | Prompt 评测；图谱/审核/对比/导入 AI |
| **M5 可交付** | 920~923, 908 | 运维/实时/RAG/MCP；集成测试全绿 |

**每 US 完成后必做**（见各 US §5）：

```bash
cd sql-lineage-server && mvn compile -q
cd sql-lineage-web && npx vitest run   # 涉及前端 US
bash scripts/integration-test.sh     # 涉及 API US（增量断言）
```

---

## 6. 与栏目 / 规则关系

- 侧栏「工作台」→ **「AI 工作区」**（`navigation-structure.mdc`）
- 布局遵循 **ali-ux** skill；Prompt 工程台在 **设置中心 → AI 分析配置**
- 统计卡片 **不再** 出现在工作区；见 US902

---

## 7. 参考文档

- [`docs/AI能力增强路线分析报告.md`](../../AI能力增强路线分析报告.md)
- [`docs/SQL血缘分析平台系统设计文档.md`](../../SQL血缘分析平台系统设计文档.md) §6.2.5
- [阶段 7 总结](阶段7-AI能力全面赋能/阶段7-AI能力全面赋能.md)
- [.agents/skills/ali-ux/SKILL.md](../../../.agents/skills/ali-ux/SKILL.md)
