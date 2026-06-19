# DTS006-006：单 API Key 限流导致 ChatCompletion 反序列化失败

> **阶段**：阶段 6 — 规划能力补全  
> **状态**：已修复（已转 US）  
> **发现日期**：2026-06-19  
> **修复日期**：2026-06-19  
> **优先级**：P0  
> **关联 US**：[us_6_09_AI限流统一治理](../us/us_6_09_AI限流统一治理/需求设计文档.md)  
> **关联 US（原）**：us_6_05_SQL文件导入增强、阶段 5 AI 智能助手

---

## 1. 现象

批量导入 / StateGraph 血缘分析时日志出现：

```
AI 服务响应异常: Error while extracting response for type
[org.springframework.ai.openai.api.OpenAiApi$ChatCompletion] and content type [application/json]
```

- 智能助手单聊**正常**（同一 `AI_API_KEY`）
- 批量导入多条 SQL 时**高频失败**
- 此前仅做 parser-only **降级**，无法保证 AI 血缘最终成功

---

## 2. 根因（结合 DeepSeek 官方文档）

| 编号 | 根因 | 官方依据 |
|------|------|----------|
| H-A | 上游返回 429/503 错误 JSON，非 `ChatCompletion` | [错误码 429/503](https://api-docs.deepseek.com/zh-cn/quick_start/error_codes) |
| H-B | 多路径并发争抢单账号配额 | [并发限速](https://api-docs.deepseek.com/zh-cn/quick_start/rate_limit)（`deepseek-v4-flash` 账号并发 2500，与 Key 数无关） |
| H-C | 聊天与导入未共享节流 | `LineageChatService` 原无 Semaphore |
| H-D | 无指数退避重试 | FAQ / 错误码建议合理规划速率、稍后重试 |
| H-E | 首次失败即降级 | `AiAnalyzeNode` 原逻辑 |

FAQ：[API 调用问题](https://api-docs.deepseek.com/zh-cn/faq#api-%E8%B0%83%E7%94%A8%E9%97%AE%E9%A2%98)

---

## 3. 修复方案（见 us_6_09）

1. **`AiApiCallHelper`**：统一 Semaphore + 指数退避（429/500/502/503 + ChatCompletion 反序列化关键词）
2. **默认 AI 并发 = 1**：`DEFAULT_MAX_CONCURRENT_AI_CALLS = 1`
3. **全路径接入**：`AiAnalyzeNode`、`LineageChatService`、`AutoFixAdapter`、`AiSuggestionAdapter`、`AiLineageAnalysisAdapter`
4. **降级策略**：重试耗尽后且有 `parserResult` 才 `skipAi`
5. **可配置**：`sqllineage.ai.retry.*`（`application.yml`）

---

## 4. 涉及文件

见 [需求设计文档](../us/us_6_09_AI限流统一治理/需求设计文档.md)

---

## 5. 验证

- [x] `AiApiCallHelperTest` 通过
- [x] `mvn test` 通过
- [ ] 批量导入 20+ 条 SQL 运行时验证（需联调）

---

## 6. 修复记录

| 字段 | 内容 |
|------|------|
| 修复日期 | 2026-06-19 |
| 转 US | us_6_09 |
| 测试结果 | `mvn test` 通过 |
