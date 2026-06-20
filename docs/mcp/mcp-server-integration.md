# MCP Server 接入指南

本文说明如何在 SQL 血缘分析平台中启用、配置与调用内置 MCP Server。

## 1. 概述

平台内置 MCP（Model Context Protocol）Server，向 AI 分析链路暴露**可开关的工具能力**（如元数据查询、血缘上下文读取等）。前端 **设置 → MCP 配置** 可查看运行状态并启用/禁用各工具。

| 项 | 说明 |
|---|---|
| 默认地址 | 与后端同进程，由 Spring 管理 |
| 配置入口 | 设置页 `McpSettings` 组件 |
| 状态 API | `GET /api/v1/ai/mcp/status` |
| 开关 API | `PUT /api/v1/ai/mcp/config` |

## 2. 启动与验证

1. 启动 `sql-lineage-server`（JDK 21，`mvn spring-boot:run`）
2. 打开前端 **设置** 页，滚动至 **MCP Server**
3. 点击 **刷新状态**，应看到 `running: true` 及工具列表
4. 若失败，检查后端日志中 MCP 相关 Bean 是否加载

## 3. 工具开关

每个工具可单独启用或禁用：

```http
PUT /api/v1/ai/mcp/config
Content-Type: application/json

{
  "toolName": "query_table_metadata",
  "enabled": true
}
```

禁用后，AI 分析节点将不再调用该工具，可用于限流或调试。

## 4. 与 AI 分析的关系

混合分析模式下，StateGraph 在 `build_context` → `ai_analyze` 阶段可注入 MCP 工具。工具返回的结构化元数据会写入上下文，提高字段消歧与 `SELECT *` 展开准确率。

## 5. 外部 MCP Client 接入（可选）

若需从 Cursor / Claude Desktop 等外部客户端连接本机 MCP：

1. 确认平台 MCP 端点已在后端暴露（见 `application.yml` 中 `mcp` 配置段）
2. 在外部客户端配置 JSON 中填写 command / URL（与后端部署方式一致）
3. 使用只读工具进行元数据探查，**勿**在生产库开启写操作类工具

示例（占位，以实际部署为准）：

```json
{
  "mcpServers": {
    "sql-lineage": {
      "url": "http://127.0.0.1:8080/api/v1/mcp/sse"
    }
  }
}
```

## 6. 故障排查

| 现象 | 处理 |
|---|---|
| 状态始终 `running: false` | 检查 AI 模块是否启用；查看启动日志 |
| 工具列表为空 | 确认 MCP 工具注册类在 Spring 扫描路径内 |
| AI 分析未调用工具 | 检查 `enable_ai_enhance` 与 MCP 工具是否均已启用 |

## 7. 相关文档

- 系统设计：`docs/SQL血缘分析平台系统设计文档.md`
- US609 AI 限流与上游错误：`docs/dev-plan/阶段6-规划能力补全/us/us_6_09_AI限流统一治理/`
