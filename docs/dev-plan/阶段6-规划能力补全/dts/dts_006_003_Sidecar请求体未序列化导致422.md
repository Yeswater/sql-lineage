# DTS006-003：Sidecar 请求体未序列化导致 422

> **阶段**：阶段 6 — 规划能力补全  
> **状态**：已修复  
> **发现日期**：2026-06-19  
> **修复日期**：2026-06-19  
> **优先级**：P0  
> **关联 US**：阶段 1 混合引擎 / 实时与 MQ 解析链路

---

## 1. 现象

日志偶发 WARN：

```
SqlGlotSidecarClient - SQLGlot Sidecar 调用失败: dialect=postgres, elapsed=28ms,
error=422 Unprocessable Entity: "{"detail":[{"type":"missing","loc":["body"],"msg":"Field required","input":null}]}"
```

- FastAPI Sidecar 收到**空 body**
- 解析回退规则引擎或整条分析失败

---

## 2. 根因

`SqlGlotSidecarClient` 使用裸 `RestClient.builder().build()`：

- 未挂载 Spring `ObjectMapper` 的 `MappingJackson2HttpMessageConverter`
- `.body(Map)` 未序列化为 JSON，`Content-Type` 非 `application/json`
- Sidecar `/parse` 要求 JSON body：`{ sql, dialect, metadata }`

与 BIDS 项目 `RestClient` 未挂 `ObjectMapper` 导致日期数组展开问题同类根因。

---

## 3. 修复

1. 构造函数注入 `ObjectMapper`
2. `RestClient` 显式注册 `MappingJackson2HttpMessageConverter`
3. POST 请求增加 `.contentType(MediaType.APPLICATION_JSON)`
4. 单测 `SqlGlotSidecarClientTest` 改为 `new SqlGlotSidecarClient(new ObjectMapper())`

---

## 4. 涉及文件

| 路径 |
|------|
| `infrastructure/lineage/SqlGlotSidecarClient.java` |
| `src/test/.../SqlGlotSidecarClientTest.java` |

---

## 5. 验证

- [x] Sidecar `/parse` 请求携带合法 JSON body
- [x] 422 `Field required ["body"]` 不再出现
- [x] `mvn test -Dtest=SqlGlotSidecarClientTest` 通过

---

## 6. 修复记录

| 字段 | 内容 |
|------|------|
| 修复日期 | 2026-06-19 |
| 关联提交 | 待提交 |
| 测试结果 | `mvn test` 通过 |
