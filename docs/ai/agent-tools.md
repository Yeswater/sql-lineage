# SQL Lineage Agent 工具清单

> 与 `GET /api/v1/ai/tools/manifest` 及 `LineageChatToolService` 保持单一来源。

## 鉴权

所有 Chat / Tool 调用需携带 JWT：

```http
Authorization: Bearer <token>
```

## 可用工具

| 工具名 | 说明 |
|--------|------|
| `impactAnalysis` | 查询指定表的下游影响 |
| `traceAnalysis` | 查询指定表的上游溯源 |
| `queryLineageByTable` | 按表名检索历史分析记录 |

## Chat 调用示例

```bash
curl -s -H "Authorization: Bearer $TOKEN" -H "Content-Type: application/json" \
  -d '{"message":"查询 orders 表的下游影响","history":"[]","sessionId":1}' \
  http://127.0.0.1:8080/api/v1/ai/chat
```

流式：

```bash
curl -N -H "Authorization: Bearer $TOKEN" -H "Content-Type: application/json" \
  -d '{"message":"查询 orders 表的下游影响","history":"[]"}' \
  http://127.0.0.1:8080/api/v1/ai/chat/stream
```

## Manifest API

```bash
curl -s -H "Authorization: Bearer $TOKEN" \
  http://127.0.0.1:8080/api/v1/ai/tools/manifest
```

返回 JSON 含 `tools[].name`、`description`、`parameters`（JSON Schema 风格）。

## MCP 配置

平台 MCP 开关与调用统计见 **设置中心 → MCP 配置**。本阶段不提供 stdio MCP Server；企业集成可通过上述 REST Chat + Tool Calling 实现。
