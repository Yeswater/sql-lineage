# Defense-in-Depth Validation（纵深防御验证）

## 概述

当你修复一个由无效数据引起的 bug（缺陷）时，在一个地方添加验证感觉就够了。但那个单点检查可能被不同的代码路径、重构或 mock（模拟）所绕过。

**核心原则：** 在数据经过的 EVERY（每一个）层进行验证。让 bug（缺陷）在结构上变得不可能出现。

## 为什么需要多层

单层验证：「我们修好了这个 bug（缺陷）」
多层防御：「我们让这个 bug（缺陷）变得不可能出现」

不同的层捕获不同的情况：
- 入口验证捕获大多数 bug（缺陷）
- 业务逻辑捕获边界情况
- 环境守卫防止特定上下文中的危险
- 调试日志在其他层失败时提供帮助

## 四个层次

### Layer 1（第一层）：入口点验证
**目的：** 在 API 边界拒绝明显无效的输入

```typescript
function createProject(name: string, workingDirectory: string) {
  if (!workingDirectory || workingDirectory.trim() === '') {
    throw new Error('workingDirectory cannot be empty');
  }
  if (!existsSync(workingDirectory)) {
    throw new Error(`workingDirectory does not exist: ${workingDirectory}`);
  }
  if (!statSync(workingDirectory).isDirectory()) {
    throw new Error(`workingDirectory is not a directory: ${workingDirectory}`);
  }
  // ... 继续执行
}
```

### Layer 2（第二层）：业务逻辑验证
**目的：** 确保数据对此操作有意义

```typescript
function initializeWorkspace(projectDir: string, sessionId: string) {
  if (!projectDir) {
    throw new Error('projectDir required for workspace initialization');
  }
  // ... 继续执行
}
```

### Layer 3（第三层）：环境守卫
**目的：** 防止在特定上下文中执行危险操作

```typescript
async function gitInit(directory: string) {
  // 在测试中，拒绝在临时目录之外执行 git init
  if (process.env.NODE_ENV === 'test') {
    const normalized = normalize(resolve(directory));
    const tmpDir = normalize(resolve(tmpdir()));

    if (!normalized.startsWith(tmpDir)) {
      throw new Error(
        `Refusing git init outside temp dir during tests: ${directory}`
      );
    }
  }
  // ... 继续执行
}
```

### Layer 4（第四层）：调试检测
**目的：** 捕获上下文以用于事后分析

```typescript
async function gitInit(directory: string) {
  const stack = new Error().stack;
  logger.debug('About to git init', {
    directory,
    cwd: process.cwd(),
    stack,
  });
  // ... 继续执行
}
```

## 应用此模式

当你找到一个 bug（缺陷）时：

1. **追踪数据流** —— 错误值从哪里产生？在哪里被使用？
2. **映射所有检查点** —— 列出数据经过的每个点
3. **在每层添加验证** —— 入口、业务、环境、调试
4. **测试每层** —— 尝试绕过第一层，验证第二层能否捕获

## 来自实际会话的示例

Bug（缺陷）：空的 `projectDir` 导致在源码目录中执行 `git init`

**数据流：**
1. Test setup → 空字符串
2. `Project.create(name, '')`
3. `WorkspaceManager.createWorkspace('')`
4. `git init` 在 `process.cwd()` 中执行

**添加的四个层次：**
- Layer（第）1：`Project.create()` 验证不为空/存在/可写
- Layer（第）2：`WorkspaceManager` 验证 projectDir 不为空
- Layer（第）3：`WorktreeManager` 在测试中拒绝在 tmpdir 之外执行 git init
- Layer（第）4：在 git init 之前记录 stack trace（堆栈跟踪）

**结果：** 所有 1847 个测试通过，bug（缺陷）变得无法复现

## 关键洞察

所有四个层次都是必要的。在测试过程中，每层都捕获了其他层遗漏的 bug（缺陷）：
- 不同的代码路径绕过了入口验证
- Mock（模拟）绕过了业务逻辑检查
- 不同平台上的边界情况需要环境守卫
- 调试日志识别了结构性的误用

**不要只停留在单个验证点。** 在每层都添加检查。
