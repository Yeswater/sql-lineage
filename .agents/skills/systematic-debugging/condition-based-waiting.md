# Condition-Based Waiting（基于条件等待）

## 概述

Flaky tests（不稳定的测试）常常通过任意延迟来猜测时机。这会产生 race condition（竞态条件），导致测试在快速机器上通过，但在负载下或 CI 中失败。

**核心原则：** 等待你实际关心的条件，而不是猜测需要多长时间。

## 何时使用

```dot
digraph when_to_use {
    "Test uses setTimeout/sleep?" [shape=diamond];
    "Testing timing behavior?" [shape=diamond];
    "Document WHY timeout needed" [shape=box];
    "Use condition-based waiting" [shape=box];

    "Test uses setTimeout/sleep?" -> "Testing timing behavior?" [label="yes"];
    "Testing timing behavior?" -> "Document WHY timeout needed" [label="yes"];
    "Testing timing behavior?" -> "Use condition-based waiting" [label="no"];
}
```

**使用时：**
- 测试中存在任意延迟（`setTimeout`、`sleep`、`time.sleep()`）
- 测试不稳定（有时通过，负载下失败）
- 测试在并行运行时超时
- 等待异步操作完成

**不要使用时：**
- 测试实际的 timing behavior（时序行为）（debounce（防抖）、throttle（节流）间隔）
- 如果使用任意超时，ALWAYS（始终）记录 WHY（原因）

## 核心模式

```typescript
// ❌ 之前：猜测时机
await new Promise(r => setTimeout(r, 50));
const result = getResult();
expect(result).toBeDefined();

// ✅ 之后：等待条件
await waitFor(() => getResult() !== undefined);
const result = getResult();
expect(result).toBeDefined();
```

## 快速模式

| Scenario（场景） | Pattern（模式） |
|----------|---------|
| 等待事件 | `waitFor(() => events.find(e => e.type === 'DONE'))` |
| 等待状态 | `waitFor(() => machine.state === 'ready')` |
| 等待计数 | `waitFor(() => items.length >= 5)` |
| 等待文件 | `waitFor(() => fs.existsSync(path))` |
| 复杂条件 | `waitFor(() => obj.ready && obj.value > 10)` |

## 实现

通用轮询函数：
```typescript
async function waitFor<T>(
  condition: () => T | undefined | null | false,
  description: string,
  timeoutMs = 5000
): Promise<T> {
  const startTime = Date.now();

  while (true) {
    const result = condition();
    if (result) return result;

    if (Date.now() - startTime > timeoutMs) {
      throw new Error(`Timeout waiting for ${description} after ${timeoutMs}ms`);
    }

    await new Promise(r => setTimeout(r, 10)); // 每 10ms 轮询一次
  }
}
```

查看本目录下的 `condition-based-waiting-example.ts` 获取包含领域特定辅助方法（`waitForEvent`, `waitForEventCount`, `waitForEventMatch`）的完整实现，来自实际调试会话。

## 常见错误

**❌ 轮询太快：** `setTimeout(check, 1)` —— 浪费 CPU
**✅ 修复：** 每 10ms 轮询一次

**❌ 没有超时：** 如果条件永远不满足则无限循环
**✅ 修复：** 始终包含超时并附带清晰的错误信息

**❌ 数据陈旧：** 在循环前缓存了状态
**✅ 修复：** 在循环内部调用 getter 以获取最新数据

## 何时使用任意超时是正确的

```typescript
// 工具每 100ms 滴答一次——需要 2 次滴答来验证部分输出
await waitForEvent(manager, 'TOOL_STARTED'); // 首先：等待条件
await new Promise(r => setTimeout(r, 200));   // 然后：等待定时行为
// 200ms = 2 次滴答，每 100ms 间隔 —— 已记录且合理
```

**要求：**
1. 首先等待触发条件
2. 基于已知的 timing（时序）（非猜测）
3. 注释说明 WHY（原因）

## 实际效果

来自调试会话（2025-10-03）：
- 修复了 3 个文件中 15 个不稳定的测试
- 通过率：60% → 100%
- 执行时间：快了 40%
- 不再有 race condition（竞态条件）
