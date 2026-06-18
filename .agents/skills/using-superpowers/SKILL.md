---
name: using-superpowers
description: 在开始任何对话时使用——建立查找和使用 skills（技能）的方式，要求在 ANY 响应（包括澄清性问题）之前调用技能
---

<SUBAGENT-STOP>
如果你是被派发来执行特定任务的 subagent（子代理），跳过本技能。
</SUBAGENT-STOP>

<EXTREMELY-IMPORTANT>
如果你觉得哪怕只有 1% 的可能性某个技能可能适用于你正在做的事情，你绝对必须调用该技能。

如果一个技能适用于你的任务，你没有选择。你必须使用它。

这是不可协商的。这不是可选的。你不能通过理性思考来逃避这一点。
</EXTREMELY-IMPORTANT>

## 指令优先级

Superpowers skills（技能）覆盖默认 system prompt（系统提示词）行为，但**用户指令始终优先**：

1. **用户的显式指令**（CLAUDE.md、GEMINI.md、AGENTS.md、直接请求）——最高优先级
2. **Superpowers skills（技能）**——在冲突时覆盖默认系统行为
3. **默认 system prompt（系统提示词）**——最低优先级

如果 CLAUDE.md、GEMINI.md 或 AGENTS.md 中说"不要使用 TDD"，而某个技能说"始终使用 TDD"，则遵循用户的指令。用户说了算。

## 如何访问 Skills（技能）

**切勿使用文件工具手动读取 skill（技能）文件**——始终使用你所在平台的技能加载机制，以便技能被正确激活。

**在 Claude Code 中：** 使用 `Skill` 工具。当你调用一个技能时，其内容会被加载并呈现给你——直接遵循即可。

**在 Codex 中：** Skills（技能）原生加载。遵循技能激活时展示的指令。

**在 Copilot CLI 中：** 使用 `skill` 工具。Skills（技能）从已安装的插件中自动发现。

**在 Gemini CLI 中：** Skills（技能）通过 `activate_skill` 工具激活。Gemini 在会话启动时加载技能元数据，并在需要时激活完整内容。

**在其他环境中：** 查看你所在平台的文档以了解技能加载方式。

## 平台适配

Skills（技能）以动作描述（"dispatch a subagent（派发子代理）"、"create a todo（创建待办事项）"、"read a file（读取文件）"）而非命名任何特定运行时的工具。关于各平台工具等价物和指令文件约定，请参阅 [claude-code-tools.md](references/claude-code-tools.md)、[codex-tools.md](references/codex-tools.md)、[copilot-tools.md](references/copilot-tools.md)、[gemini-tools.md](references/gemini-tools.md)、[pi-tools.md](references/pi-tools.md) 和 [antigravity-tools.md](references/antigravity-tools.md)。Gemini CLI 用户通过 GEMINI.md 自动加载工具映射。

# 使用 Skills（技能）

## 规则

**在任何响应或动作之前调用相关或请求的技能。** 即使只有 1% 的可能性某个技能可能适用，你也应该调用技能来检查。如果调用的技能最终不适用于当前情况，你不需要使用它。

```dot
digraph skill_flow {
    "User message received" [shape=doublecircle];
    "About to enter plan mode?" [shape=doublecircle];
    "Already brainstormed?" [shape=diamond];
    "Invoke brainstorming skill" [shape=box];
    "Might any skill apply?" [shape=diamond];
    "Invoke the skill" [shape=box];
    "Announce: 'Using [skill] to [purpose]'" [shape=box];
    "Has checklist?" [shape=diamond];
    "Create a todo per item" [shape=box];
    "Follow skill exactly" [shape=box];
    "Respond (including clarifications)" [shape=doublecircle];

    "About to enter plan mode?" -> "Already brainstormed?";
    "Already brainstormed?" -> "Invoke brainstorming skill" [label="no"];
    "Already brainstormed?" -> "Might any skill apply?" [label="yes"];
    "Invoke brainstorming skill" -> "Might any skill apply?";

    "User message received" -> "Might any skill apply?";
    "Might any skill apply?" -> "Invoke the skill" [label="yes, even 1%"];
    "Might any skill apply?" -> "Respond (including clarifications)" [label="definitely not"];
    "Invoke the skill" -> "Announce: 'Using [skill] to [purpose]'";
    "Announce: 'Using [skill] to [purpose]'" -> "Has checklist?";
    "Has checklist?" -> "Create a todo per item" [label="yes"];
    "Has checklist?" -> "Follow skill exactly" [label="no"];
    "Create a todo per item" -> "Follow skill exactly";
}
```

## 警示标志（Red Flags）

以下想法意味着 STOP——你正在为之找理由：

| 想法（Thought） | 现实（Reality） |
|---------|---------|
| "这只是个简单的问题" | 问题就是任务。检查是否有技能可用。 |
| "我需要更多上下文" | 技能检查在澄清性问题之前进行。 |
| "让我先探索代码库" | 技能告诉你如何探索。先检查。 |
| "我可以快速查看 git/文件" | 文件缺乏对话上下文。检查是否有技能可用。 |
| "让我先收集信息" | 技能告诉你如何收集信息。 |
| "这不需要正式的技能" | 如果有技能存在，就用它。 |
| "我记得这个技能" | 技能会演变。阅读当前版本。 |
| "这不算是任务" | 动作 = 任务。检查是否有技能可用。 |
| "用这个技能杀鸡用牛刀了" | 简单的事情会变得复杂。使用它。 |
| "我先只做这一件事" | 在做任何事情之前先检查。 |
| "这感觉很有成效" | 缺乏纪律的行动是浪费时间。技能可以防止这种情况。 |
| "我知道那是什么意思" | 知道概念 ≠ 使用技能。调用它。 |

## 技能优先级

当多个技能都可能适用时，按以下顺序使用：

1. **先处理流程型技能**（brainstorming（头脑风暴）、systematic-debugging（系统化调试））——这些决定如何接近任务
2. **再使用实现型技能**（frontend-design（前端设计）、mcp-builder（MCP 构建器））——这些指导执行

"让我们构建 X" → 先进行头脑风暴，然后使用实现型技能。
"修复这个 Bug" → 先进行系统化调试，然后使用领域特定技能。

## 技能类型

**刚性技能**（TDD、systematic-debugging（系统化调试））：精确遵循。不要为了适应而放弃纪律。

**弹性技能**（patterns（模式））：根据上下文调整原则。

技能本身会告诉你它属于哪种类型。

## 用户指令

用户指令说 WHAT（做什么），而不是 HOW（怎么做）。"添加 X"或"修复 Y"并不意味着可以跳过工作流程。
