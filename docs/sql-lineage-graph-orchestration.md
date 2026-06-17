# SQL 血缘分析 Graph 流程编排设计文档

## 1. 背景与目标

### 1.1 现状

当前 SQL 血缘分析流程使用**多线程 + 手动编排**方式运行：

- `SqlLineageOrchestratorService` 使用 `CompletableFuture` + 线程池并发处理多条 SQL
- 每条 SQL 分析流程在 `processSingleSql()` 方法中硬编码：SQL 规范化 → MD5 去重检查 → AI 分析
- 流程节点状态通过 `AnalysisFlowNodeService` 手动记录（`markRunning` / `markCompleted` / `markFailed`）
- 代码逻辑分散在多个 `try-catch` 块中，流程变更需修改大段方法

### 1.2 目标

引入 **Spring AI Alibaba Graph**（基于 LangGraph4j 的状态图框架）对解析流程进行**声明式编排**：

- 将分析流程定义为**有向无环图（DAG）**
- 每个步骤封装为独立的 **Graph Node**
- 通过**共享状态对象（`AnalysisState`）**在节点间传递数据
- 每个节点自动记录执行状态到 `analysis_flow_node` 表
- 前端通过 WebSocket / 轮询查看实时流程状态

### 1.3 优势

| 对比项 | 当前多线程编排 | Spring AI Graph 编排 |
|--------|---------------|---------------------|
| 流程定义 | 代码硬编码 | 声明式 Graph |
| 状态管理 | 手动传递 | 共享 State 对象 |
| 可观测性 | 手动埋点 | 节点自动跟踪 |
| 可扩展性 | 修改大段代码 | 增减节点即可 |
| 条件分支 | if-else | 条件边（ConditionalEdge） |
| 错误处理 | try-catch 散落 | 节点内统一处理 |

## 2. 整体架构

![整体架构](./diagrams/architecture-overview.png)

### 2.1 分层说明

- **Interfaces 层**：`LineageController` / `SystemController` — REST API 入口
- **Application 层**：`SqlLineageOrchestratorService` — Graph 编排入口；`AnalysisTaskService` / `AnalysisFlowNodeService` / `AnalysisErrorLogService` — 流程跟踪服务
- **Domain 层**：`SqlLineageResult` / `AnalysisTask` / `AnalysisError` — 领域模型
- **Infrastructure 层**：`AiLineageAnalysisAdapter` — AI 调用适配器；`MetadataUseCase` — 元数据查询；`SqlNormalizer` — SQL 工具；Mapper/Entity — 持久化

## 3. Spring AI Alibaba Graph 设计

### 3.1 状态图

![Spring AI Graph 工作流](./diagrams/spring-ai-graph-workflow.png)

### 3.2 节点定义

| 节点名称 | 节点 ID | 职责 | 输入 → 输出 |
|---------|---------|------|-----------|
| **NormalizeSQL** | `normalize_sql` | SQL 规范化、计算 MD5 | `sqlText` → `normalizedSql`, `sqlMd5` |
| **CheckDuplicate** | `check_duplicate` | 查询数据库检查 MD5 是否已存在 | `sqlMd5` → `isDuplicate` |
| **ExtractTables** | `extract_tables` | 从 SQL 中提取涉及的表名 | `sqlText` → `tableNames` |
| **BuildContext** | `build_context` | 查询基线元数据 + 上下文记忆 | `tableNames` → `contextPrompt` |
| **AiAnalyze** | `ai_analyze` | 调用 AI 大模型进行血缘分析 | `sqlText + contextPrompt` → `aiResponse` |
| **ParseResponse** | `parse_response` | 解析 AI 返回的 JSON | `aiResponse` → `SqlLineageResult` |
| **PersistResult** | `persist_result` | 持久化分析结果到数据库 | `SqlLineageResult` → `analysisId` |

### 3.3 条件边

| 源节点 | 目标节点 | 条件 |
|--------|---------|------|
| CheckDuplicate | **SKIP_END**（终端） | `isDuplicate == true` |
| CheckDuplicate | ExtractTables | `isDuplicate == false` |
| 任意节点 | PersistResult（失败时） | 节点执行异常 → 记录错误日志后继续 |

### 3.4 共享状态对象 `AnalysisState`

```java
public class AnalysisState {
    private String taskId;           // 所属任务 ID
    private Long flowNodeId;         // 当前流程节点 ID
    private String sqlText;          // 原始 SQL
    private String normalizedSql;    // 规范化后的 SQL
    private String sqlMd5;           // MD5 值
    private boolean isDuplicate;     // 是否重复
    private Set<String> tableNames;  // 提取的表名集合
    private String contextPrompt;    // 构建的上下文提示词
    private String aiResponse;       // AI 原始响应
    private SqlLineageResult result; // 解析后的分析结果
    private Long analysisId;         // 持久化后的记录 ID
    private String error;            // 错误信息（非空表示有错误）
}
```

## 4. 时序流程

![时序图](./diagrams/sequence-diagram.png)

1. **用户** 在 Web 前端提交 SQL
2. **前端** POST 到 `LineageController`
3. **Controller** 创建 `AnalysisTask`（状态：PENDING）
4. **Controller** 调用 `StateGraph.run()` 启动图流程
5. **Graph 节点依次执行**：
   - **NormalizeSQL** → 标记 flow_node RUNNING → 完成 → COMPLETED
   - **CheckDuplicate** → 查询数据库 → 重复则走 SKIP_END
   - **ExtractTables** → 提取表名
   - **BuildContext** → 查询元数据
   - **AiAnalyze** → 调用 AI（DeepSeek）
   - **ParseResponse** → 解析 JSON
   - **PersistResult** → 写入数据库
6. **Graph 执行完成** → 更新 Task 状态为 COMPLETED
7. **前端轮询** GET /api/v1/system/flow-nodes?taskId=xxx 获取实时状态
8. **前端更新** 时间线组件展示流程节点状态

## 5. 数据库模型

### 5.1 新增/修改表

详见 `migration_v2.sql`，核心表：

- `analysis_task` — 批处理任务（总条数、成功/失败/跳过数、状态）
- `analysis_flow_node` — 流程节点（节点名、状态、输入/输出、耗时）
- `analysis_error_log` — 错误日志（SQL 文本、错误类型、重试状态）

### 5.2 核心索引

| 表名 | 索引 | 用途 |
|------|------|------|
| `analysis_task` | `task_id` UNIQUE | 任务唯一标识 |
| `analysis_flow_node` | `(task_id, node_order)` | 按任务查询流程节点 |
| `analysis_error_log` | `(task_id, retry_status)` | 按任务查询错误 |

## 6. 后端实现

### 6.1 新增依赖

```xml
<dependency>
    <groupId>com.alibaba.cloud</groupId>
    <artifactId>spring-ai-alibaba-graph-starter</artifactId>
    <version>1.0.0</version>
</dependency>
```

### 6.2 代码结构

```
application/lineage/
├── AnalysisTaskService.java          # 批处理任务服务（已有）
├── AnalysisFlowNodeService.java      # 流程节点服务（已有）
├── AnalysisErrorLogService.java      # 错误日志服务（已有）
├── SqlLineageOrchestratorService.java # 编排服务（重构）
└── graph/
    ├── AnalysisState.java            # 图共享状态
    ├── LineageStateGraph.java        # 图定义与构建
    └── nodes/
        ├── NormalizeSqlNode.java     # SQL 规范化节点
        ├── CheckDuplicateNode.java   # MD5 去重检查节点
        ├── ExtractTablesNode.java    # 表名提取节点
        ├── BuildContextNode.java     # 上下文构建节点
        ├── AiAnalyzeNode.java        # AI 分析节点
        ├── ParseResponseNode.java    # 响应解析节点
        └── PersistResultNode.java    # 结果持久化节点
```

### 6.3 核心代码设计

```java
// 图构建
@Bean
public StateGraph<AnalysisState> lineageAnalysisGraph(
        NormalizeSqlNode normalizeNode,
        CheckDuplicateNode duplicateNode,
        ExtractTablesNode extractNode,
        BuildContextNode contextNode,
        AiAnalyzeNode aiNode,
        ParseResponseNode parseNode,
        PersistResultNode persistNode) {
    
    StateGraph<AnalysisState> graph = new StateGraph<>(AnalysisState::new);
    
    // 添加节点
    graph.addNode("normalize_sql", normalizeNode);
    graph.addNode("check_duplicate", duplicateNode);
    graph.addNode("extract_tables", extractNode);
    graph.addNode("build_context", contextNode);
    graph.addNode("ai_analyze", aiNode);
    graph.addNode("parse_response", parseNode);
    graph.addNode("persist_result", persistNode);
    
    // 定义边
    graph.setEntryPoint("normalize_sql");
    graph.addEdge("normalize_sql", "check_duplicate");
    
    // 条件边：去重判断
    graph.addConditionalEdge("check_duplicate", 
        state -> state.isDuplicate() ? "skip_end" : "extract_tables",
        Map.of("extract_tables", "extract_tables", "skip_end", END));
    
    graph.addEdge("extract_tables", "build_context");
    graph.addEdge("build_context", "ai_analyze");
    graph.addEdge("ai_analyze", "parse_response");
    graph.addEdge("parse_response", "persist_result");
    graph.addEdge("persist_result", END);
    
    return graph;
}
```

## 7. 前端实现

### 7.1 页面路由

| 路径 | 页面 | 功能 |
|------|------|------|
| `/` | LineageList | 分析历史列表 + 新分析 / Excel 导入 |
| `/detail/:id` | LineageDetail | 血缘详情 + 图谱可视化 |
| `/errors` | ErrorLogView | 错误日志管理 + 重试 |
| `/thread-pools` | ThreadPoolMonitor | 线程池状态监控 |
| `/flow-tracking` | **FlowTrackView** | 流程状态跟踪（实时） |

### 7.2 FlowTrackView 功能

- 任务列表：显示最近 N 个批处理任务
- 进度条：总条数 / 成功 / 失败 / 跳过
- 流程详情对话框：Element Plus Timeline 展示每个节点
- 实时轮询：每 3 秒自动刷新当前任务的流程节点状态
- 节点颜色：COMPLETED=绿色, RUNNING=蓝色(脉冲), FAILED=红色, SKIPPED=橙色, PENDING=灰色

## 8. 错误处理策略

| 错误类型 | 处理方式 |
|---------|---------|
| SQL 为空 | 标记节点 SKIPPED，记录错误日志 |
| SQL 重复 | 标记节点 SKIPPED，更新跳过计数 |
| AI 调用超时 | 标记节点 FAILED，记录错误日志（可重试）|
| AI 返回格式异常 | 标记节点 FAILED，记录错误日志（可重试）|
| 持久化失败 | 标记节点 FAILED，不影响 Graph 继续执行 |

## 9. 可观测性

- **流程节点表** (`analysis_flow_node`)：记录每个节点名称、状态、开始/完成时间、耗时
- **错误日志表** (`analysis_error_log`)：记录失败详情、重试次数、重试状态
- **任务表** (`analysis_task`)：聚合统计（总数/成功/失败/跳过）
- **线程池监控**：可查看当前线程池负载、队列积压

## 10. 后续优化方向

1. **WebSocket 推送**：替代前端轮询，Graph 节点状态变更时实时推送
2. **Graph 可视化**：在后端生成 Graphviz / Mermaid 图，前端展示 DAG
3. **节点重试**：为 AI 调用节点添加自动重试策略（当前在 AiLineageAnalysisAdapter 中已有重试）
4. **并行节点**：对于多条 SQL 可使用 `ParallelNode` 并发执行
5. **人机审核节点**：在关键步骤插入审核节点，需要人工确认后继续
