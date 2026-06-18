---
name: requesting-code-review
description: 完成任务、实现主要功能或合并前验证工作是否符合需求时使用
---

# 请求代码审查（Requesting Code Review）

派遣一个 code reviewer（代码审查员）subagent（子代理）在问题扩散之前捕获它们。审查者会获得精心构造的评估上下文——而不是你的会话历史。这让审查者专注于工作成果，而不是你的思考过程，同时为你的持续工作保留上下文。

**核心原则：** 尽早审查，经常审查。

## 何时请求审查

**必须审查：**
- 在 subagent-driven development（子代理驱动开发）中每个任务之后
- 完成主要功能之后
- 合并到主分支之前

**可选但有价值：**
- 卡住时（新的视角）
- 重构之前（基线检查）
- 修复复杂 bug 之后

## 如何请求

**1. 获取 Git SHA：**
```bash
BASE_SHA=$(git rev-parse HEAD~1)  # or origin/main
HEAD_SHA=$(git rev-parse HEAD)
```

**2. 派遣 code reviewer（代码审查员）subagent（子代理）：**

派遣一个 `general-purpose`（通用）subagent，填写 [code-reviewer.md](code-reviewer.md) 中的模板

**占位符：**
- `{DESCRIPTION}` - 你所构建内容的简要总结
- `{PLAN_OR_REQUIREMENTS}` - 它应该做什么
- `{BASE_SHA}` - 起始提交
- `{HEAD_SHA}` - 结束提交

**3. 对反馈采取行动：**
- 立即修复关键（Critical）问题
- 在继续之前修复重要（Important）问题
- 记录次要（Minor）问题留待后续
- 如果审查者错了，可以进行反驳（附上理由）

## 示例

```
[刚刚完成任务 2：添加验证函数]

你：让我在继续之前请求代码审查（code review）。

BASE_SHA=$(git log --oneline | grep "Task 1" | head -1 | awk '{print $1}')
HEAD_SHA=$(git rev-parse HEAD)

[派遣 code reviewer subagent]
  DESCRIPTION: 添加了 verifyIndex() 和 repairIndex()，支持 4 种问题类型
  PLAN_OR_REQUIREMENTS: docs/superpowers/plans/deployment-plan.md 中的任务 2
  BASE_SHA: a7981ec
  HEAD_SHA: 3df7661

[Subagent 返回]:
  优势（Strengths）: 架构清晰，有真实的测试
  问题（Issues）:
    重要（Important）: 缺少进度指示器
    次要（Minor）: 报告间隔使用了魔法数字（100）
  评估（Assessment）: 可以继续

你：[修复进度指示器]
[继续执行任务 3]
```

## 与工作流的集成

**Subagent-Driven Development（子代理驱动开发）：**
- 在**每个**任务之后进行审查
- 在问题累积之前捕获它们
- 在进入下一个任务之前修复

**执行计划（Executing Plans）：**
- 在每个任务之后或自然的检查点进行审查
- 获取反馈，应用，继续

**临时开发（Ad-Hoc Development）：**
- 合并前进行审查
- 卡住时进行审查

## 警示标志

**绝不：**
- 因为"很简单"而跳过审查
- 忽略关键（Critical）问题
- 带着未修复的重要（Important）问题继续
- 与有效的技术反馈争论

**如果审查者错了：**
- 用技术理由进行反驳
- 展示证明其有效的代码/测试
- 请求澄清

查看模板：[code-reviewer.md](code-reviewer.md)
