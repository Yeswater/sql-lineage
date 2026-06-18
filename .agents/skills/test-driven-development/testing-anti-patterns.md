# 测试反模式

**在以下情况下请阅读本文档：** 编写或修改测试、添加模拟对象（mock），或想要在生产代码中添加仅测试使用的方法时。

## 概述

测试必须验证真实行为，而不是模拟行为。模拟对象（mock）是隔离的手段，而不是被测试的目标。

**核心原则：** 测试代码做了什么，而不是模拟对象（mock）做了什么。

**遵循严格的 TDD 可以防止这些反模式。**

## 铁律

```
1. 绝不测试模拟行为
2. 绝不在生产类中添加仅测试使用的方法
3. 绝不不了解依赖关系就进行模拟
```

## 反模式 1：测试模拟行为

**违规示例：**
```typescript
// ❌ BAD: Testing that the mock exists
test('renders sidebar', () => {
  render(<Page />);
  expect(screen.getByTestId('sidebar-mock')).toBeInTheDocument();
});
```

**为什么这是错的：**
- 你在验证模拟对象（mock）能工作，而不是组件能工作
- 模拟对象存在时测试通过，不存在时测试失败
- 对真实行为毫无说明

**你的人类搭档（human partner）会问：** "我们是在测试模拟对象的行为吗？"

**修复方法：**
```typescript
// ✅ GOOD: Test real component or don't mock it
test('renders sidebar', () => {
  render(<Page />);  // Don't mock sidebar
  expect(screen.getByRole('navigation')).toBeInTheDocument();
});

// OR if sidebar must be mocked for isolation:
// Don't assert on the mock - test Page's behavior with sidebar present
```

### 检查关卡

```
在对任何模拟元素进行断言（assert）之前：
  问自己："我是在测试真实组件的行为，还是仅仅在测试模拟对象的存在？"

  如果是在测试模拟对象的存在：
    停下来——删除这个断言，或者解除对组件的模拟

  改为测试真实行为
```

## 反模式 2：在生产代码中添加仅测试使用的方法

**违规示例：**
```typescript
// ❌ BAD: destroy() only used in tests
class Session {
  async destroy() {  // Looks like production API!
    await this._workspaceManager?.destroyWorkspace(this.id);
    // ... cleanup
  }
}

// In tests
afterEach(() => session.destroy());
```

**为什么这是错的：**
- 生产类被仅测试使用的代码污染了
- 如果不小心在生产中调用会很危险
- 违反了 YAGNI（你不会需要它）和关注点分离（separation of concerns）
- 混淆了对象生命周期与实体生命周期

**修复方法：**
```typescript
// ✅ GOOD: Test utilities handle test cleanup
// Session has no destroy() - it's stateless in production

// In test-utils/
export async function cleanupSession(session: Session) {
  const workspace = session.getWorkspaceInfo();
  if (workspace) {
    await workspaceManager.destroyWorkspace(workspace.id);
  }
}

// In tests
afterEach(() => cleanupSession(session));
```

### 检查关卡

```
在向生产类添加任何方法之前：
  问自己："这个方法只在测试中使用吗？"

  如果是：
    停下来——不要添加
    把它放到测试工具（test utilities）中

  问自己："这个类是否拥有该资源的生命周期？"

  如果否：
    停下来——这个类不适合放这个方法
```

## 反模式 3：不了解依赖关系就进行模拟

**违规示例：**
```typescript
// ❌ BAD: Mock breaks test logic
test('detects duplicate server', () => {
  // Mock prevents config write that test depends on!
  vi.mock('ToolCatalog', () => ({
    discoverAndCacheTools: vi.fn().mockResolvedValue(undefined)
  }));

  await addServer(config);
  await addServer(config);  // Should throw - but won't!
});
```

**为什么这是错的：**
- 被模拟的方法有测试依赖的副作用（写入配置）
- 过度模拟"为了安全"反而破坏了实际行为
- 测试因错误原因通过或以神秘方式失败

**修复方法：**
```typescript
// ✅ GOOD: Mock at correct level
test('detects duplicate server', () => {
  // Mock the slow part, preserve behavior test needs
  vi.mock('MCPServerManager'); // Just mock slow server startup

  await addServer(config);  // Config written
  await addServer(config);  // Duplicate detected ✓
});
```

### 检查关卡

```
在模拟任何方法之前：
  停下来——先别模拟

  1. 问："真实方法有什么副作用（side effects）？"
  2. 问："这个测试是否依赖其中某些副作用？"
  3. 问："我完全理解这个测试需要什么吗？"

  如果依赖副作用：
    在更低层级进行模拟（实际的慢速/外部操作）
    或者使用保留必要行为的测试替身（test doubles）
    而不是测试依赖的那个高层方法

  如果不确定测试依赖什么：
    先用真实实现运行测试
    观察实际需要发生什么
    然后在正确的层级添加最小化的模拟

  危险信号：
    - "我模拟这个是为了安全"
    - "这个可能很慢，最好模拟掉"
    - 不了解依赖链就开始模拟
```

## 反模式 4：不完整的模拟对象

**违规示例：**
```typescript
// ❌ BAD: Partial mock - only fields you think you need
const mockResponse = {
  status: 'success',
  data: { userId: '123', name: 'Alice' }
  // Missing: metadata that downstream code uses
};

// Later: breaks when code accesses response.metadata.requestId
```

**为什么这是错的：**
- **不完整的模拟隐藏了结构假设**——你只模拟了你知道的字段
- **下游代码可能依赖你未包含的字段**——静默失败
- **测试通过但集成失败**——模拟不完整，真实 API 完整
- **错误的信心**——测试对真实行为毫无证明力

**铁律：** 模拟真实世界中存在的**完整**数据结构，而不仅仅是你当前测试使用的字段。

**修复方法：**
```typescript
// ✅ GOOD: Mirror real API completeness
const mockResponse = {
  status: 'success',
  data: { userId: '123', name: 'Alice' },
  metadata: { requestId: 'req-789', timestamp: 1234567890 }
  // All fields real API returns
};
```

### 检查关卡

```
在创建模拟响应之前：
  检查："真实 API 响应包含哪些字段？"

  操作：
    1. 从文档/示例中查看实际的 API 响应
    2. 包含系统下游可能消费的所有字段
    3. 验证模拟对象与真实响应模式完全匹配

  关键：
    如果你在创建模拟对象，你必须理解完整的结构
    不完整的模拟会在代码依赖遗漏字段时静默失败

  如果不确定：包含所有已知字段
```

## 反模式 5：把集成测试当作事后补救

**违规示例：**
```
✅ 实现完成
❌ 没写测试
"准备测试"
```

**为什么这是错的：**
- 测试是实现的一部分，不是可选的后续工作
- TDD 本应捕获这个问题
- 没有测试就不能说完成了

**修复方法：**
```
TDD 周期：
1. 编写会失败的测试
2. 实现功能使其通过
3. 重构
4. 然后才能声称完成
```

## 当模拟对象变得过于复杂时

**警告信号：**
- 模拟设置比测试逻辑还长
- 为了让测试通过而模拟所有东西
- 模拟对象缺少真实组件拥有的方法
- 模拟对象一改，测试就坏

**你的人类搭档（human partner）会问：** "这里真的需要用模拟对象吗？"

**考虑：** 使用真实组件的集成测试通常比复杂的模拟对象更简单

## TDD 如何防止这些反模式

**为什么 TDD 有帮助：**
1. **先写测试** → 迫使你思考你到底在测试什么
2. **看它失败** → 确认测试测的是真实行为，而不是模拟对象
3. **最简实现** → 仅测试使用的方法不会混进来
4. **真实依赖** → 在模拟之前，你就能看到测试实际需要什么

**如果你在测试模拟行为，你就违反了 TDD**——你在没有先看测试针对真实代码失败的情况下添加了模拟对象。

## 快速参考

| 反模式 | 修复方法 |
|--------------|-----|
| 对模拟元素做断言 | 测试真实组件或解除模拟 |
| 生产代码中的仅测试方法 | 移到测试工具中 |
| 不了解依赖就模拟 | 先理解依赖，最小化模拟 |
| 不完整的模拟对象 | 完整镜像真实 API |
| 把测试当事后补救 | TDD——先写测试 |
| 过于复杂的模拟对象 | 考虑集成测试 |

## 危险信号

- 断言检查 `*-mock` 的测试 ID
- 方法只在测试文件中被调用
- 模拟设置占测试的 50% 以上
- 移除模拟对象后测试失败
- 无法解释为什么需要模拟
- "为了安全模拟一下"

## 底线

**模拟对象（mock）是隔离的工具，不是被测试的对象。**

如果 TDD 揭示你正在测试模拟行为，那你就走错了方向。

修复方法：测试真实行为，或者质疑你为什么要使用模拟对象。
