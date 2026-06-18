# 视觉伴侣指南

基于浏览器的视觉脑暴伴侣工具，用于展示模拟图（mockup）、图表和各种选项。

## 何时使用

每个问题单独决定，而非每个会话统一决定。判断标准：**用户通过"看"会比通过"读"理解得更好吗？**

**当内容本身是视觉化时，使用浏览器：**

- **UI 模拟图（mockup）**——线框图（wireframe）、布局、导航结构、组件设计
- **架构图**——系统组件、数据流、关系映射
- **并排视觉对比**——比较两种布局、两种配色方案、两种设计方向
- **设计打磨**——当问题涉及外观和感觉、间距、视觉层级时
- **空间关系**——状态机、流程图、实体关系（以图表形式呈现）

**当内容是文本或表格时，使用终端：**

- **需求和范围问题**——"X 是什么意思？"、"哪些功能在范围内？"
- **概念性 A/B/C 选择**——从用文字描述的方法中挑选
- **权衡列表**——优缺点（Pros/Cons）、对比表格
- **技术决策**——API 设计、数据建模、架构方案选择
- **澄清性问题**——任何答案是用文字表达，而非视觉偏好的问题

关于 UI 话题的问题不自动等同于视觉问题。"你想要哪种向导？"是概念性问题——用终端。"这些向导布局中哪个感觉对？"是视觉性问题——用浏览器。

## 工作原理

服务器监听一个目录中的 HTML 文件，并将最新的文件提供给浏览器。你向 `screen_dir` 写入 HTML 内容，用户在浏览器中看到它，并可以点击选择选项。选择结果记录到 `state_dir/events`，你可以在下一轮回复中读取。

**内容片段 vs 完整文档：** 如果你的 HTML 文件以 `<!DOCTYPE` 或 `<html` 开头，服务器会原样提供（仅注入辅助脚本）。否则，服务器会自动将你的内容包裹在框架模板中——添加页眉、CSS 主题、连接状态和所有交互基础设施。**默认使用内容片段。** 只有在需要完全控制页面时才编写完整文档。

## 启动会话

```bash
# 在用户批准伴侣之后启动。--open 会在首页创建时自动打开用户浏览器；
# --project-dir 会持久化保存模拟图并支持同端口重启。
scripts/start-server.sh --project-dir /path/to/project --open

# 返回：{"type":"server-started","port":52341,
#           "url":"http://localhost:52341/?key=ab12…",
#           "screen_dir":"/path/to/project/.superpowers/brainstorm/12345-1706000000/content",
#           "state_dir":"/path/to/project/.superpowers/brainstorm/12345-1706000000/state"}
```

从响应中保存 `screen_dir` 和 `state_dir`。使用 `--open` 参数时，当推送首页时浏览器会自动打开——你不需要让用户手动打开，但仍然分享 URL 作为备用（无头/远程环境不会自动打开）。

**URL 包含会话密钥（`?key=…`）。** 服务器拒绝任何不带密钥的请求，因此始终给用户 `url` 字段中的**完整** URL——永远不要去掉查询字符串，也不要给出裸的 `http://host:port`。密钥用于保护 HTTP 和 WebSocket 访问，防止其他浏览器标签页或网络上其他机器查看屏幕内容或注入事件。首次加载后，浏览器会通过 cookie 记住密钥，因此刷新页面和 `/files/*` 资源无需重复提供密钥。

**查找连接信息：** 服务器将其启动 JSON 写入 `$STATE_DIR/server-info`。如果你是在后台启动服务器且没有捕获到标准输出，读取该文件即可获取 URL 和端口。使用 `--project-dir` 时，检查 `<project>/.superpowers/brainstorm/` 目录下的会话文件夹。

**注意：** 将项目根目录作为 `--project-dir` 传入，以便模拟图（mockup）持久保存到 `.superpowers/brainstorm/` 并在服务器重启后依然可用。否则文件会存到 `/tmp` 并被清理。如果尚未添加 `.superpowers/` 到 `.gitignore`，提醒用户添加。

**按平台启动服务器：**

**Claude Code：**
```bash
# 默认模式即可——脚本会自行将服务器放到后台运行。
scripts/start-server.sh --project-dir /path/to/project --open
```

在 Windows 上，脚本会自动检测并切换到前台模式（该模式会阻塞工具调用）。在 Bash 工具调用中使用 `run_in_background: true`，使服务器在对话轮次间持续运行，然后在下一轮读取 `$STATE_DIR/server-info` 获取 URL 和端口。

**Codex：**
```bash
# Codex 会回收后台进程。脚本会自动检测 CODEX_CI 环境变量
# 并切换到前台模式。正常运行即可——无需额外参数。
scripts/start-server.sh --project-dir /path/to/project --open
```

**Gemini CLI：**
```bash
# 使用 --foreground 参数，并在 shell 工具调用上设置
# is_background: true，使进程在对话轮次间持续运行
scripts/start-server.sh --project-dir /path/to/project --open --foreground
```

**Copilot CLI：**
```bash
# 使用 --foreground 参数，并通过 bash 工具以 "async" 模式启动
# 服务器，使进程在对话轮次间持续运行。捕获返回的 shellId，
# 以便之后需要时通过 read_bash / stop_bash 与其交互。
scripts/start-server.sh --project-dir /path/to/project --open --foreground
```

**其他环境：** 服务器必须在对话轮次间在后台持续运行。如果你的环境会回收分离的进程，请使用 `--foreground` 并通过你所在平台的后台执行机制启动命令。

如果浏览器无法访问 URL（在远程/容器化环境中很常见），请绑定一个非回环地址（non-loopback host）：

```bash
scripts/start-server.sh \
  --project-dir /path/to/project \
  --host 0.0.0.0 \
  --url-host localhost
```

使用 `--url-host` 控制返回的 URL JSON 中打印的主机名。

## 循环流程

1. **确认服务器存活**，然后**写入 HTML** 到 `screen_dir` 中的新文件：
   - **必需：在引用 URL 或推送屏幕之前，确认服务器正在运行。** 检查 `$STATE_DIR/server-info` 是否存在，且 `$STATE_DIR/server-stopped` 不存在。如果已关闭，使用**相同的 `--project-dir`** 重新运行 `start-server.sh` 重启——它会复用同一端口，因此用户打开的标签页会自动重新连接（服务器关闭时会显示"暂停"遮罩层），你不需要发送新 URL。服务器空闲 4 小时后自动退出（可通过 `--idle-timeout-minutes` 配置）。
   - 使用有语义的文件名：`platform.html`、`visual-style.html`、`layout.html`
   - **永远不要重用文件名**——每个屏幕使用新文件
   - 使用文件创建工具——**永远不要使用 cat/heredoc**（会在终端中产生大量干扰输出）
   - 服务器自动提供最新的文件

2. **告诉用户预期内容并结束本轮：**
   - 提醒用户 URL（每一步都要，不仅仅是第一次）
   - 简要文字说明屏幕上的内容（例如，"展示了主页的 3 种布局选项"）
   - 请用户在终端中回复："看一看，告诉我你的想法。如果想选择某个选项，点一下就可以。"

3. **下一轮开始时**——用户在终端中回复后：
   - 如果存在 `$STATE_DIR/events` 则读取它——其中包含用户在浏览器中的交互（点击、选择）记录，以 JSON 行（JSON lines）格式保存
   - 结合用户的终端文字，获取完整图景
   - 终端消息是主要反馈；`state_dir/events` 提供结构化交互数据

4. **迭代或推进**——如果反馈导致当前屏幕需要修改，写一个新文件（例如 `layout-v2.html`）。只有在当前步骤得到确认后才进入下一个问题。

5. **回到终端时卸载**——当下一步不需要浏览器时（例如澄清性问题、权衡讨论），推送一个等待屏幕来清除陈旧内容：

   ```html
   <!-- filename: waiting.html (or waiting-2.html, etc.) -->
   <div style="display:flex;align-items:center;justify-content:center;min-height:60vh">
     <p class="subtitle">Continuing in terminal...</p>
   </div>
   ```

   这可以防止用户在对话已经推进后还盯着一个已解决的选择。当下一个视觉性问题出现时，像往常一样推送新的内容文件。

6. 重复直到完成。

## 编写内容片段

只需编写页面内部的内容。服务器会自动将其包裹在框架模板中（页眉、主题 CSS、连接状态和所有交互基础设施）。

**最小示例：**

```html
<h2>Which layout works better?</h2>
<p class="subtitle">Consider readability and visual hierarchy</p>

<div class="options">
  <div class="option" data-choice="a" onclick="toggleSelect(this)">
    <div class="letter">A</div>
    <div class="content">
      <h3>Single Column</h3>
      <p>Clean, focused reading experience</p>
    </div>
  </div>
  <div class="option" data-choice="b" onclick="toggleSelect(this)">
    <div class="letter">B</div>
    <div class="content">
      <h3>Two Column</h3>
      <p>Sidebar navigation with main content</p>
    </div>
  </div>
</div>
```

仅此而已。不需要 `<html>`、CSS 或 `<script>` 标签。服务器会提供所有这些。

## 可用的 CSS 类

框架模板为你的内容提供以下 CSS 类：

### 选项（A/B/C 选择）

```html
<div class="options">
  <div class="option" data-choice="a" onclick="toggleSelect(this)">
    <div class="letter">A</div>
    <div class="content">
      <h3>Title</h3>
      <p>Description</p>
    </div>
  </div>
</div>
```

**多选：** 在容器上添加 `data-multiselect` 属性，允许用户选择多个选项。每次点击切换选项的选中样式。

```html
<div class="options" data-multiselect>
  <!-- same option markup — users can select/deselect multiple -->
</div>
```

### 卡片（视觉设计）

```html
<div class="cards">
  <div class="card" data-choice="design1" onclick="toggleSelect(this)">
    <div class="card-image"><!-- mockup content --></div>
    <div class="card-body">
      <h3>Name</h3>
      <p>Description</p>
    </div>
  </div>
</div>
```

### 模拟图容器

```html
<div class="mockup">
  <div class="mockup-header">Preview: Dashboard Layout</div>
  <div class="mockup-body"><!-- your mockup HTML --></div>
</div>
```

### 分屏视图（并排）

```html
<div class="split">
  <div class="mockup"><!-- left --></div>
  <div class="mockup"><!-- right --></div>
</div>
```

### 优缺点

```html
<div class="pros-cons">
  <div class="pros"><h4>Pros</h4><ul><li>Benefit</li></ul></div>
  <div class="cons"><h4>Cons</h4><ul><li>Drawback</li></ul></div>
</div>
```

### 模拟元素（线框图构建块）

```html
<div class="mock-nav">Logo | Home | About | Contact</div>
<div style="display: flex;">
  <div class="mock-sidebar">Navigation</div>
  <div class="mock-content">Main content area</div>
</div>
<button class="mock-button">Action Button</button>
<input class="mock-input" placeholder="Input field">
<div class="placeholder">Placeholder area</div>
```

### 排版和分区

- `h2` — 页面标题
- `h3` — 分区标题
- `.subtitle` — 标题下方的副文本
- `.section` — 带底部间距的内容块
- `.label` — 小型大写标签文本

## 浏览器事件格式

当用户在浏览器中点击选项时，交互记录写入 `$STATE_DIR/events`（每行一个 JSON 对象）。当你推送新屏幕时，该文件会自动清空。

```jsonl
{"type":"click","choice":"a","text":"Option A - Simple Layout","timestamp":1706000101}
{"type":"click","choice":"c","text":"Option C - Complex Grid","timestamp":1706000108}
{"type":"click","choice":"b","text":"Option B - Hybrid","timestamp":1706000115}
```

完整的事件流展示了用户的探索路径——他们可能会在最终确定前点击多个选项。最后一个 `choice` 事件通常是最终选择，但点击的模式可以揭示犹豫或值得询问的偏好。

如果 `$STATE_DIR/events` 不存在，说明用户没有与浏览器交互——仅使用终端文本。

## 设计技巧

- **根据问题的性质调整保真度**——布局问题用线框图，打磨问题用精细化设计
- **在每页解释清楚问题**——"哪种布局看起来更专业？"而不是仅仅"选一个"
- **推进前先迭代**——如果反馈导致当前屏幕需要修改，写一个新版本
- **每屏最多 2-4 个选项**
- **在需要时使用真实内容**——对于摄影作品集，使用真实图片（如 Unsplash）。占位符内容会掩盖设计问题。
- **保持模拟图简单**——专注于布局和结构，而非像素级完美的设计

## 文件命名

- 使用有语义的名称：`platform.html`、`visual-style.html`、`layout.html`
- 永远不要重用文件名——每个屏幕必须是一个新文件
- 对于迭代版本：追加版本后缀，如 `layout-v2.html`、`layout-v3.html`
- 服务器按修改时间提供最新文件

## 清理

```bash
scripts/stop-server.sh $SESSION_DIR
```

如果会话使用了 `--project-dir`，模拟图（mockup）文件会持久保存在 `.superpowers/brainstorm/` 中供以后参考。只有 `/tmp` 中的会话会在停止时被删除。

## 参考

- 框架模板（CSS 参考）：`scripts/frame-template.html`
- 辅助脚本（客户端）：`scripts/helper.js`
