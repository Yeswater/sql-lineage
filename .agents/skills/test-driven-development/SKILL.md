---
name: test-driven-development
description: 在实现任何功能或 Bug 修复之前使用，先编写测试代码
---

# 测试驱动开发（TDD）

## 概述

先写测试。看它失败。写最简代码让它通过。

**核心原则：** 如果你没有亲眼看到测试失败，你就无法确定测试是否验证了正确的东西。

**违反规则的字面意思就是在违反规则的精神。**

## 何时使用

**始终使用：**
- 新功能
- Bug 修复
- 重构（refactoring）
- 行为变更

**例外情况（请询问你的人类搭档（human partner））：**
- 一次性原型
- 生成的代码
- 配置文件

想着"就这一次跳过 TDD"？停下来。那是在找借口。

## 铁律

```
没有先写失败测试的，禁止写生产代码
```

先写了代码再写测试？删掉。重新开始。

**没有例外：**
- 不要留着"作参考"
- 不要在写测试时"改造"它
- 不要看它
- 删就是删

根据测试全新实现。就这样。

## 红-绿-重构（Red-Green-Refactor）

```dot
digraph tdd_cycle {
    rankdir=LR;
    red [label="RED\nWrite failing test", shape=box, style=filled, fillcolor="#ffcccc"];
    verify_red [label="Verify fails\ncorrectly", shape=diamond];
    green [label="GREEN\nMinimal code", shape=box, style=filled, fillcolor="#ccffcc"];
    verify_green [label="Verify passes\nAll green", shape=diamond];
    refactor [label="REFACTOR\nClean up", shape=box, style=filled, fillcolor="#ccccff"];
    next [label="Next", shape=ellipse];

    red -> verify_red;
    verify_red -> green [label="yes"];
    verify_red -> red [label="wrong\nfailure"];
    green -> verify_green;
    verify_green -> refactor [label="yes"];
    verify_green -> green [label="no"];
    refactor -> verify_green [label="stay\ngreen"];
    verify_green -> next;
    next -> red;
}
```

### RED - 编写会失败的测试

编写一个最简测试，展示应该发生什么。

<Good>
```typescript
test('retries failed operations 3 times', async () => {
  let attempts = 0;
  const operation = () => {
    attempts++;
    if (attempts < 3) throw new Error('fail');
    return 'success';
  };

  const result = await retryOperation(operation);

  expect(result).toBe('success');
  expect(attempts).toBe(3);
});
```
名称清晰，测试真实行为，只测一件事
</Good>

<Bad>
```typescript
test('retry works', async () => {
  const mock = jest.fn()
    .mockRejectedValueOnce(new Error())
    .mockRejectedValueOnce(new Error())
    .mockResolvedValueOnce('success');
  await retryOperation(mock);
  expect(mock).toHaveBeenCalledTimes(3);
});
```
名称模糊，测试的是模拟对象（mock）而不是代码
</Bad>

**要求：**
- 一种行为
- 名称清晰
- 真实代码（除非不可避免，否则不用模拟对象（mock））

### 验证 RED - 看它失败

**必须执行。切勿跳过。**

```bash
npm test path/to/test.test.ts
```

确认：
- 测试失败（不是报错）
- 失败信息符合预期
- 失败是因为功能缺失（不是拼写错误）

**测试通过了？** 你在测试已有行为。修改测试。

**测试报错了？** 修复错误，重新运行直到正确失败。

### GREEN - 最简代码

编写最简单的代码来通过测试。

<Good>
```typescript
async function retryOperation<T>(fn: () => Promise<T>): Promise<T> {
  for (let i = 0; i < 3; i++) {
    try {
      return await fn();
    } catch (e) {
      if (i === 2) throw e;
    }
  }
  throw new Error('unreachable');
}
```
刚好够通过
</Good>

<Bad>
```typescript
async function retryOperation<T>(
  fn: () => Promise<T>,
  options?: {
    maxRetries?: number;
    backoff?: 'linear' | 'exponential';
    onRetry?: (attempt: number) => void;
  }
): Promise<T> {
  // YAGNI
}
```
过度设计了
</Bad>

不要添加功能、重构其他代码或"改进"超出测试范围的内容。

### 验证 GREEN - 看它通过

**必须执行。**

```bash
npm test path/to/test.test.ts
```

确认：
- 测试通过
- 其他测试仍通过
- 输出干净（没有错误、警告）

**测试失败了？** 修复代码，不是测试。

**其他测试失败了？** 立即修复。

### REFACTOR - 清理

只有在通过后（green）才能做：
- 消除重复
- 改进命名
- 提取辅助方法

保持测试通过。不要添加行为。

### 重复

下一个功能的下一个会失败的测试。

## 好测试的标准

| 质量 | 好 | 差 |
|---------|------|-----|
| **最简** | 测试一件事。名称中出现"和"？拆开。 | `test('validates email and domain and whitespace')` |
| **清晰** | 名称描述行为 | `test('test1')` |
| **展示意图** | 展示期望的 API | 模糊了代码应该做什么 |

## 为什么顺序很重要

**"我会在之后写测试来验证它是否工作"**

在代码之后编写的测试会立即通过。立即通过证明不了什么：
- 可能测了错误的东西
- 可能测的是实现细节，而不是行为
- 可能遗漏了你忘记的边界情况
- 你从未看到它捕获过 Bug

测试优先迫使你亲眼看到测试失败，证明它确实在测试某些东西。

**"我已经手动测试了所有边界情况"**

手动测试是临时的。你以为测试了所有情况，但实际上：
- 没有记录你测试了什么
- 代码变更后无法重新运行
- 压力下容易遗漏情况
- "我试过能跑" ≠ 全面覆盖

自动化测试是系统性的。它们每次都以相同方式运行。

**"删除 X 小时的工作太浪费了"**

沉没成本谬误。时间已经花掉了。你现在要选择的是：
- 删除并用 TDD 重写（再花 X 小时，高置信度）
- 保留并在之后添加测试（30 分钟，低置信度，很可能有 Bug）

真正的"浪费"是保留你无法信任的代码。没有真正测试的工作代码就是技术债务。

**"TDD 太教条了，务实意味着要灵活变通"**

TDD 本身就是务实的：
- 在提交前发现 Bug（比事后调试更快）
- 防止回归（测试立即捕获破坏）
- 记录行为（测试展示如何使用代码）
- 支持重构（自由修改，测试会捕获破坏）

"务实"的捷径 = 在生产中调试 = 更慢。

**"之后写测试也能达到同样的目标——重要的是精神而不是形式"**

不对。之后写的测试回答的是"这段代码是干什么的？"测试优先回答的是"这段代码应该干什么？"

之后写的测试会被你的实现所影响。你测试的是你构建出来的东西，而不是需求要求的东西。你验证的是你记得的边界情况，而不是新发现的边界情况。

测试优先迫使你在实现之前发现边界情况。之后写测试验证的是你全都记得（但你并没有）。

之后花 30 分钟写测试 ≠ TDD。你得到了覆盖率，但失去了测试有效的证明。

## 常见借口

| 借口（Excuse） | 现实（Reality） |
|--------|---------|
| "太简单了不需要测试" | 简单的代码也会坏。测试只需要 30 秒。 |
| "我之后会补测试" | 立即通过的测试证明不了什么。 |
| "之后写测试也能达到同样的目标" | 之后测试 = "这段代码是干什么的？" 测试优先 = "这段代码应该干什么？" |
| "已经手动测试过了" | 临时 ≠ 系统性。没有记录，不能重新运行。 |
| "删除 X 小时的成果太浪费" | 沉没成本谬误。保留未经验证的代码就是技术债务。 |
| "留着作参考，再写测试" | 你还是会改造它。那还是在之后测试。删就是删。 |
| "需要先探索一下" | 没问题。扔掉探索代码，从 TDD 开始。 |
| "测试难写 = 设计不清晰" | 听听测试的声音。难测试 = 难使用。 |
| "TDD 会拖慢我" | TDD 比调试更快。务实 = 测试优先。 |
| "手动测试更快" | 手动测试不能证明边界情况。每次修改你都得重新测试。 |
| "现有代码没有测试" | 你正在改进它。为现有代码添加测试。 |

## 危险信号 - 停下来重新开始

- 先写了代码再写测试
- 实现之后才写测试
- 测试立即通过
- 无法解释为什么测试失败了
- 测试"之后再补"
- 找借口说"就这一次"
- "我已经手动测试过了"
- "之后写测试也能达到同样的目的"
- "重要的是精神而不是形式"
- "留着作参考"或"改造现有代码"
- "已经花了 X 小时，删了太浪费"
- "TDD 太教条，我要务实"
- "这次不一样，因为……"

**所有这些意味着：删除代码。用 TDD 重新开始。**

## 示例：Bug 修复

**Bug：** 空邮箱被接受

**RED**
```typescript
test('rejects empty email', async () => {
  const result = await submitForm({ email: '' });
  expect(result.error).toBe('Email required');
});
```

**验证 RED**
```bash
$ npm test
FAIL: expected 'Email required', got undefined
```

**GREEN**
```typescript
function submitForm(data: FormData) {
  if (!data.email?.trim()) {
    return { error: 'Email required' };
  }
  // ...
}
```

**验证 GREEN**
```bash
$ npm test
PASS
```

**REFACTOR**
如果需要，为多个字段提取校验逻辑。

## 验证清单

在标记工作完成之前：

- [ ] 每个新函数/方法都有测试
- [ ] 在实现之前亲眼看到每个测试失败
- [ ] 每个测试因预期原因失败（功能缺失，不是拼写错误）
- [ ] 编写最简代码通过每个测试
- [ ] 所有测试通过
- [ ] 输出干净（没有错误、警告）
- [ ] 测试使用真实代码（除非不可避免，否则不用模拟对象（mock））
- [ ] 覆盖了边界情况和错误

不能勾选所有项？你跳过了 TDD。重新开始。

## 卡住时怎么办

| 问题 | 解决方案 |
|---------|----------|
| 不知道怎么测试 | 写下你期望的 API。先写断言。询问你的人类搭档（human partner）。 |
| 测试太复杂 | 设计太复杂。简化接口。 |
| 必须模拟所有东西 | 代码耦合太紧。使用依赖注入（dependency injection）。 |
| 测试的准备工作量太大 | 提取辅助方法。还是复杂？简化设计。 |

## 与调试的整合

发现 Bug？编写会失败的测试来复现它。遵循 TDD 周期。测试既修复了问题又防止了回归。

绝不在没有测试的情况下修复 Bug。

## 测试反模式

在添加模拟对象（mock）或测试工具时，请阅读 [testing-anti-patterns.md](testing-anti-patterns.md) 以避免常见陷阱：
- 测试模拟行为而不是真实行为
- 在生产类中添加仅测试使用的方法
- 不了解依赖关系就进行模拟

## 最终规则

```
生产代码 → 测试存在且先失败
否则 → 不是 TDD
```

没有人类搭档（human partner）的允许，绝无例外。
