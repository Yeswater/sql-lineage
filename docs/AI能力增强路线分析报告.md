# SQL Lineage 项目 AI 能力全景评估与增强路线图

> 作者：高级架构师 AI 评审视角
> 日期：2026-06-21
> 版本：v1.0

---

## 一、项目业务全景

### 1.1 核心定位

企业级 SQL 血缘分析平台，采用 **DDD 四层架构 + 端口-适配器模式**，以 **传统解析器（SQLGlot + JSqlParser）与 AI 大模型（DeepSeek V4）混合引擎** 为核心，提供从 SQL 解析 → 血缘分析 → 冲突检测 → 自动修复 → 图谱可视化 → 影响/溯源分析的端到端能力。

### 1.2 技术栈

| 层 | 技术 |
|---|---|
| 后端 | Java 21 + Spring Boot 3.3.5 + MyBatis-Plus 3.5.14 |
| AI 框架 | Spring AI 1.0.0 + Spring AI Alibaba Graph（StateGraph 编排） |
| AI 模型 | DeepSeek V4（deepseek-v4-flash，temperature=0.1） |
| SQL 解析器 | SQLGlot Sidecar（Python/FastAPI，30+ 方言）+ JSqlParser 5.0（本地回退） |
| 消息队列 | RocketMQ（异步导入/实时 CDC） |
| 数据库 | PostgreSQL |
| 缓存 | Redis |
| 前端 | Vue 3 + Vite + Pinia + Element Plus + @antv/g6 5.x 图引擎 |
| 部署 | Docker Compose（含 Prometheus/Grafana 监控）|

### 1.3 12 大核心业务能力

| # | 能力 | 说明 |
|---|------|------|
| 1 | **混合血缘分析引擎** | SQLGlot/JSqlParser + DeepSeek V4 双轨分析，7 档置信度标注 |
| 2 | **StateGraph 工作流编排** | 9 节点 DAG：标准化→去重→解析器分析→AI分析→融合→持久化 |
| 3 | **冲突检测与自动修复** | Parser vs AI 结果差异检测，AI 诊断根因并给出修复建议 |
| 4 | **人工诊断面板** | PARSER/AI/REJECT 三种裁决方式 + 审核记录追踪 |
| 5 | **Excel/JSON/SQL 一键导入** | 文件解析 → SQL 生成 → 血缘分析全链路 |
| 6 | **血缘浏览** | BFS 下游影响分析 + DFS 上游溯源分析 + 全局力导向图谱 |
| 7 | **实时血缘追踪** | CDC 模拟器 + RocketMQ 流式处理 + WebSocket 推送 |
| 8 | **AI 智能对话** | 基于分析上下文的 7 类场景问答 |
| 9 | **Schema 智能推断** | AI 推测未知表结构 + 一键确认/忽略 |
| 10 | **MCP Server** | 暴露血缘工具供外部 AI Agent 调用 |
| 11 | **数据源与元数据管理** | JDBC 自动采集 + Schema 变更检测 |
| 12 | **运维监控** | 线程池/MQ/AI 调用/Prometheus 指标 |

### 1.4 AI 能力现状评估（5 大模块）

| AI 模块 | 实现方式 | 评分 | 核心不足 |
|---|---|---|---|
| AI 血缘分析 | ChatClient + DeepSeek V4 + 固定 Prompt | ⭐⭐⭐ | 单模型、单轮调用、无 RAG、无 few-shot |
| AI 自动修复 | ChatClient + DeepSeek V4 + 固定 Prompt | ⭐⭐⭐ | 同上，且不学习用户修正 |
| AI Schema 推断 | ChatClient + DeepSeek V4 + 固定 Prompt | ⭐⭐ | 无校验机制，无法验证准确性 |
| AI 智能对话 | ChatClient + DeepSeek V4 + 固定 System Prompt | ⭐⭐⭐ | 无向量检索，仅基于当前上下文 |
| MCP Server | Spring AI MCP 框架 | ⭐⭐ | 仅占位实现，未完整开放能力 |

---

## 二、金牌差距分析

### 2.1 AI 比赛评委评分权重预测

| 维度 | 权重 | 说明 |
|---|---|---|
| 🎯 创新性（Novelty） | 25% | 方案是否新颖独特，是否有原创思想 |
| 🏗️ 技术深度（Depth） | 25% | 技术实现是否扎实，AI 应用深度 |
| 🖥️ 演示体验（Demo Impact） | 20% | 现场演示是否令人印象深刻 |
| 📈 工程成熟度（Engineering） | 15% | 架构、可维护性、测试覆盖 |
| 💼 商业价值（Business Value） | 15% | 能否解决真实业务问题 |

### 2.2 当前预估评分：75-80 分（银牌水平）

```
创新性:      ⭐⭐⭐⭐  70分  ← 混合引擎新颖，但不是纯AI创新
技术深度:    ⭐⭐⭐⭐  75分  ← DDD架构扎实，但AI调用层较浅
演示体验:    ⭐⭐⭐   65分  ← 图谱漂亮，但AI交互无惊喜感
工程成熟度:  ⭐⭐⭐⭐⭐ 90分  ← 测试覆盖、限流、监控、架构都很强
商业价值:    ⭐⭐⭐⭐⭐ 85分  ← 痛点明确，场景真实
─────────────────────────────────────────
总分:       ~77分（银牌水平）
```

### 2.3 关键差距根因

当前 AI 使用停留在 **"大模型当 API 调"** 的初级阶段：

1. **调用模式单一** — 所有调用都是 `ChatClient.prompt().system().user().call().content()` 的简单模式
2. **Prompt 零管理** — 固定字符串常量硬编码在 Java 代码中，无版本管理、无动态构建、无 A/B 测试
3. **单模型锁定** — 仅 DeepSeek V4，无智能路由、无降级策略、无多模型 ensemble
4. **无反馈闭环** — 用户人工修正冲突后，AI 模型不会有任何改进
5. **无评估体系** — 没有任何 AI 准确率、召回率、幻觉率的度量指标
6. **无经验复用** — 历史分析经验完全无法被后续分析参考（无 RAG/向量化）
7. **AI 交互平淡** — "提交 SQL → 等待 → 展示 JSON" 的流水线，无对话感、无智能感

---

## 三、金牌增强方案（7 大方向）

### 方向 1：多智能体协作架构（Multi-Agent System）⭐ 最高亮眼度

**核心理念**：将单一大模型调用拆解为多个专业 AI Agent 协作，每个 Agent 负责一个领域，通过仲裁与辩论机制达成共识。

```
                    ┌──────────────────────┐
                    │  Orchestrator Agent   │ ← 调度总控
                    │  (主图编排+任务分配)    │
                    └──────────┬───────────┘
          ┌────────────────────┼────────────────────┐
          ▼                    ▼                    ▼
   ┌──────────────┐   ┌──────────────┐   ┌──────────────┐
   │ Parser Agent │   │ Schema Agent │   │ Lineage      │
   │ SQL语法解析   │   │ 表结构推断    │   │ Reasoner     │
   │ AST提取+方言  │   │ CTE展开+别名  │   │ 血缘推理      │
   └──────────────┘   └──────────────┘   └──────────────┘
          │                    │                    │
          └────────────────────┼────────────────────┘
                               ▼
                    ┌──────────────────────┐
                    │  Conflict Resolver   │ ← 争议仲裁
                    │  冲突仲裁+置信度评估   │
                    └──────────┬───────────┘
                               ▼
                    ┌──────────────────────┐
                    │  Quality Assurance   │ ← 质量质检
                    │  自洽性检查+幻觉检测   │
                    └──────────────────────┘
```

**评委亮点**：
- Agent 之间的"辩论"过程可可视化展示，技术展示感极强
- 每个 Agent 的思考过程可展开查看，体现可解释性
- 与现有 StateGraph 架构天然契合，改造风险可控

### 方向 2：自学习反馈闭环（Self-Learning Loop）⭐ 最体现工程深度

**核心理念**：用户每次人工修正都在帮助系统进步，形成"使用 → 反馈 → 改进 → 提升"的正向循环。

```
用户人工修正冲突 ──→ 记录修正对(parser/AI/人工裁决)
       │                        │
       ▼                        ▼
  在线评估指标             积累高质量 Fine-tuning 数据集
  (AI准确率趋势)                  │
                                  ▼
                           定期微调 Prompt / 模型
                                  │
                                  ▼
                            A/B 测试验证改进
                                  │
                                  ▼
                           部署更优版本
```

**评委亮点**：
- 展示 "系统越用越聪明" 的演进曲线
- 人工修正 → 数据积累 → 模型微调 → 准确率提升 的完整 AI 工程闭环
- 体现真正的 MLOps 思维

### 方向 3：RAG 增强分析（Retrieval-Augmented Generation）⭐ 最具实用价值

**核心理念**：每次分析时自动检索历史相似 SQL 的分析结果作为参考，让 AI 站在历史经验上工作。

```
分析 SQL: "INSERT INTO dws_sales SELECT ... FROM ods_orders JOIN dim_product"

         ▼
  ┌──────────────────┐
  │ Embedding Model  │ ──→ 向量检索相似历史分析 ──→ Top-3 类似SQL的血缘模式
  │ (SQL+Schema编码)  │
  └──────────────────┘
         ▼
  ┌──────────────────┐
  │ 知识图谱检索     │ ──→ 企业级业务词条(如 "sales_amt = price*qty")
  │ (业务术语→表字段) │
  └──────────────────┘
         ▼
  ┌──────────────────┐
  │ Few-shot 组装    │ ──→ 动态构建Prompt，注入相似案例
  │ (动态Prompt构建)  │
  └──────────────────┘
         ▼
      DeepSeek V4 → 更精准的血缘分析结果
```

**评委亮点**：
- 展示 "AI 能记忆和复用历史经验" 的能力
- 完整技术栈：向量化 → 检索 → 排序 → 注入 Prompt
- 现场 Demo："分析一条新 SQL，AI 自动调用了 3 条相似历史作为参考"

### 方向 4：自然语言交互式血缘分析（NL2Lineage）⭐ 最让评委"哇"

**核心理念**：用户可以用自然语言与血缘系统对话，AI 理解意图后自动执行图遍历、影响分析等操作，返回自然语言结果。

**场景 A：自然语言查询**
```
用户："查询所有引用了 customer 表的 ETL 任务，以及它们对下游的影响"

AI：理解意图 → 调用 BFS 遍历下游 → 聚合结果 →
"共发现 12 个下游任务依赖 customer 表：
 ● 3 个直接下游：ods_customer_daily, rpt_customer_360, dws_user_profile
 ● 变更 customer 表会影响 2 张报表和 1 个数据挖掘模型
 ● 建议优先关注 rpt_customer_360（数据延迟 2 小时）"
```

**场景 B：交互式图谱问答**
```
用户点击图上的表节点 → AI 悬浮窗出现
用户："这张表的数据来源和更新频率？"
AI：溯源分析 + 元数据查询 →
"数据来自 Kafka topic: cdc_customer，通过 ods_customer_incr 
每 10 分钟增量同步，全量刷新在凌晨 2:00"
```

**评委亮点**：
- Demo 效果炸裂 — 图谱上点击 + 自然语言问答
- 展示 Multi-Hop 推理（表 → 任务 → 影响 → 业务建议）
- 将技术性很强的血缘分析转化为业务人员可用的工具

### 方向 5：可解释 AI + 置信度校准（Explainable AI）⭐ 最体现技术品味

**核心理念**：每条血缘关系不再是黑盒输出，而是附带完整的推理链和置信度依据。

```
┌──────────────────────────────────────────────────────────┐
│  source: ods_orders.user_id → target: dws_sales.user_id   │
│                                                          │
│  置信度: 92% (AI_HIGH)                                    │
│  依据: INSERT...SELECT 直接映射, 字段名完全一致             │
│                                                          │
│  推理链:                                                  │
│    1. Parser 识别到 INSERT...SELECT 模式 ✓                │
│    2. 字段名 user_id 在 source 和 target 完全匹配 ✓        │
│    3. AI 语义验证未发现歧义 ✓                              │
│    4. 置信度 = PARSER_HIGH(0.85) × AI_CONFIRM(1.08) = 92% │
│                                                          │
│  替代路径: ods_user.user_id → dws_sales.user_id  (置信度 20%) │
└──────────────────────────────────────────────────────────┘
```

**评委亮点**：
- 展示 AI 的"思考过程"，而非黑盒输出
- 置信度校准曲线 — 预测置信度 vs 实际准确率的对比
- 每条关系可追溯、可审计

### 方向 6：智能成本调度（Cost-Aware Routing）⭐ 最体现工程成熟度

**核心理念**：根据 SQL 复杂度和业务需求动态选择分析路径，在成本和质量间取得最优平衡。

```
SQL 进入
   │
   ▼
┌────────────────┐
│ SQL 复杂度     │── 简单(<10行,无CTE/JOIN) ──→ JSqlParser ONLY
│ 分类器 (ML+规则) │                            (0 AI成本, 毫秒级)
└────────────────┘
   │ 复杂
   ▼
┌────────────────┐
│ 方言/类型路由  │── DDL ────────────→ 轻量模型(廉价)
│               │── 简单DML ─────────→ 中等模型
│               │── 复杂DML/存储过程 ──→ DeepSeek V4(最强)
└────────────────┘
   │
   ▼
结果融合 + 置信度评估
```

**评委亮点**：
- 展示工程化的 AI 成本控制思维
- "同样的预算，系统能处理 10 倍于对手的 SQL 量"
- SQL 复杂度分类器可用 LightGBM + 规则特征实现

### 方向 7：AI 质量仪表盘（AI Quality Dashboard）⭐ 最体现数据驱动

**核心理念**：用数据度量 AI 表现，让每一次改进都有据可依。

| 指标 | 说明 | 计算方法 |
|---|---|---|
| AI 血缘准确率 | 基于人工确认的冲突修复统计准确率 | 准确率 = 采纳建议数 / 总建议数 |
| 分 SQL 类型准确率 | DDL/DML/DQL/存储过程分别统计 | 按 sqlType 分组计算 |
| 分方言准确率 | MySQL vs PostgreSQL vs Hive 对比 | 按 dialect 分组计算 |
| 置信度校准误差 | ECE（Expected Calibration Error） | 预测置信度 vs 实际准确率 |
| AI 响应延迟 | P50/P95/P99 分布 | DeepSeek 调用耗时统计 |
| 幻觉率 | 被人工标记为错误的 AI 建议占比 | 拒绝建议数 / 总建议数 |
| 反馈采纳率 | 用户采纳 AI 建议的比率 | 采纳数 / (采纳数 + 拒绝数) |

**评委亮点**：
- 数据驱动的 AI 质量管理思维
- 可现场对比 "增强前 vs 增强后" 的准确率变化
- 所有指标带历史趋势，展现持续改进能力

---

## 四、推荐实施路线图

```
阶段1（2周）— Quick Wins，演示效果最大化
├── 方向4: 自然语言交互式血缘分析（Demo 效果最炸裂）
├── 方向5: 可解释 AI + 推理链展示（技术品味体现）
└── 方向7: AI 质量仪表盘基础版（数据驱动思维）

阶段2（3周）— 深度工程化，拉开技术差距
├── 方向3: RAG 增强分析（向量检索 + few-shot）
├── 方向1: 多智能体协作（Parser/Schema/Lineage/QA Agent）
└── 方向6: 智能成本调度（SQL 复杂度分类 + 模型路由）

阶段3（2周）— 闭环进化，展现 AI 成熟度
├── 方向2: 自学习反馈闭环（修正 → 微调 → 评估）
├── 方向1 完善: Conflict Resolver Agent + Agent 辩论机制
└── 方向7 完善: 完整 AI 质量仪表盘 + 趋势分析
```

---

## 五、增强后评分预测

```
创新性:      ⭐⭐⭐⭐⭐  95分  ← 多智能体协作+Agent辩论，业内少见
技术深度:    ⭐⭐⭐⭐⭐  95分  ← RAG+自学习闭环+RLHF，全栈AI工程化
演示体验:    ⭐⭐⭐⭐⭐  95分  ← 图谱上自然语言问答，现场效果炸裂
工程成熟度:  ⭐⭐⭐⭐⭐  90分  ← 保持原有高水准+AI质量仪表盘
商业价值:    ⭐⭐⭐⭐⭐  90分  ← 企业真正可用的智能血缘平台
─────────────────────────────────────────
总分:       ~93分（金牌水平）
```

---

## 六、最具亮点建议 Top 3

如果只选 3 个足以让评委"眼前一亮"的方向：

1. **🥇 多智能体协作 + Agent"辩论"机制** — 展示 AI"思考过程"和"团队协作"，视觉化呈现每个 Agent 的观点和最终裁决，这在国内 AI 比赛中极为罕见

2. **🥇 自然语言交互式血缘分析** — 在 G6 图谱上点击表节点，用自然语言提问，AI 即时回答。Demo 效果碾压传统的 REST API 调用展示

3. **🥇 自学习反馈闭环** — 展示"系统越用越聪明"的趋势图：初始准确率 70% → 100 次修正后 92%。证明项目不是"AI 玩具"，而是可进化的生产级系统

---

## 附录：当前项目 AI 相关类文件索引

| 分类 | 文件路径 |
|---|---|
| AI 调用入口 | `AiApiCallHelper.java` |
| AI 配置 | `SpringAiConfig.java`, `AiCallProperties.java` |
| AI 血缘分析（图模式） | `AiAnalyzeNode.java` |
| AI 血缘分析（适配器模式） | `AiLineageAnalysisAdapter.java` |
| 自动修复 | `AutoFixUseCase.java`, `AutoFixAdapter.java` |
| 冲突检测 | `ConflictDetector.java` |
| 冲突审核 | `ConflictReviewSupport.java` |
| Schema 推断 | `SchemaSuggestionUseCase.java`, `AiSuggestionAdapter.java` |
| AI 对话 | `LineageChatService.java` |
| MCP Server | `McpToolService.java`, `McpServerConfig.java` |
| AI 错误拦截 | `DeepSeekAiResponseInterceptor.java` |
| StateGraph 编排 | `LineageStateGraph.java` |
| 融合引擎 | `LineageFusionEngine.java` |
| Prompt 位置 | `AiAnalyzeNode.SYSTEM_PROMPT`, `AutoFixAdapter.PROMPT_TEMPLATE`, `AiSuggestionAdapter.PROMPT_TEMPLATE`, `LineageChatService.SYSTEM_PROMPT` |
| 前端 AI 组件 | `AIChatWidget.vue`, `AutoFixReview.vue`, `ConflictReviewPanel.vue`, `ConflictReviewExpand.vue`, `SchemaSuggestionDialog.vue` |
