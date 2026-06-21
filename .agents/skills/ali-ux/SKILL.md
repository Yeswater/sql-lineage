---
name: ali-ux
description: 企业后台 UX 规范 — 设置中心 Hub 布局，极简无边框分栏、紧凑白卡片、轻表头，避免大面积空白、头重脚轻表格、按钮四散。
---

# 企业后台 UX 规范（ali-ux）

> 信息架构：**侧栏一项入口 → 内部分组导航 → 无边框白卡片内容区**。

## 何时使用

- 新建/改造 **设置中心**（`/settings/*`）子页
- 新建/改造 **系统管理**（`/settings/admin/*`）列表页
- 用户反馈：空白过多、表格头太重、折叠面板难找、按钮散落

## 布局骨架（三段式）

```
┌──────────────────────────────────────────────────────┐
├─ 左栏 188px ──┬─ 右栏白卡片（flex:1）─────────────────┤
│ 【个人偏好】   │  标题 + 一行说明                      │
│  · 外观设置    │  ─────────────────────────          │
│  · 解析引擎    │  表单 / 筛选条 / 表格                 │
│ 【系统管理】   │  （内容贴边，padding 16~20）           │
│  · 用户管理    │                                      │
└───────────────┴──────────────────────────────────────┘
```

| 层级 | 组件 | 路径 |
|------|------|------|
| Hub 壳 | `SettingsHubLayout.vue` | `views/settings/` |
| 左栏分组 | `settingsHubNav.ts` | `shared/` |
| 表单配置页 | `AliFormPanel` + `AliFieldHint` | `components/layout/ali/` |
| 列表管理页 | `AliListPage` | `components/layout/ali/` |
| 样式 | `ali-hub.css` | `styles/`（已在 `main.js` 全局引入） |

**禁止**在 Hub 子页再套 `PageShell` 或重复面包屑。

## 视觉原则（艺术品级）

- **左栏**：无边框无底色，仅文字排列；选中项用极浅蓝色底 + 主题色文字
- **右栏**：白色背景圆角 6px，无边框无阴影；与左栏间距 12px
- **间距**：基于 8px 节奏，卡片内边距 16px
- **表头**：`font-size: 12px; font-weight: 500`；表格行高 44px
- **按钮**：主操作在标题行右侧；筛选区灰底紧凑条

## 反模式清单（强制避免）

| ❌ 反模式 | ✅ 正确做法 |
|----------|------------|
| 内容区大面积留白（`padding: 48px`、空 `el-card`） | 卡片内边距 **16px**；表单 `label-width` **120~140px** |
| 表头 600 字重 + 大 padding（头重脚轻） | Hub 内表格 thead **500 字重 / 12px / padding 8px** |
| 默认 `el-collapse` 藏说明 | 表单项下 **`AliFieldHint`** 灰色 12px 常显说明 |
| 标题行一个按钮、筛选行又一排、表格上方再 scattered | **`AliListPage`**：`#actions` 放主按钮，`#filter` 灰底紧凑条 |
| 侧栏「平台配置」+「系统管理」并列 | 侧栏仅 **「设置中心」**；内部分 **个人偏好 / 系统管理** |
| 无权限仍展示系统管理空分组 | `SettingsHubLayout` 按 `v-hasPermi` 过滤 admin 子项 |
| 左栏 + 右栏双边框 box-in-box | 左栏无边框仅文字，右栏底色区分无边框 |
| 卡片 `border + border-radius + box-shadow` 三件套 | 仅圆角白底，无边框无阴影 |

## AliFormPanel（个人偏好 / 表单类）

```vue
<AliFormPanel title="外观设置" description="调整血缘图谱和分析结果的视觉呈现方式。">
  <el-form label-width="120px" label-position="left">
    <div class="ali-form-panel__section-title">血缘图谱</div>
    <el-form-item label="滚轮缩放">
      <el-switch v-model="value" />
      <AliFieldHint :text="desc('key')" />
    </el-form-item>
  </el-form>
  <template #footer>
    <el-button type="primary">保存</el-button>
  </template>
</AliFormPanel>
```

- 分区用 **`ali-form-panel__section-title`**，不用 `el-divider` 撑高度
- 保存类操作放 **`#footer` 右对齐**，不要散落在表单项之间

## AliListPage（系统管理 / 列表类）

```vue
<AliListPage title="用户管理">
  <template #actions>
    <el-button type="primary" v-hasPermi="['system:user:add']">新增用户</el-button>
  </template>
  <template #filter>
    <el-input v-model="keyword" style="width: 220px" />
    <el-button type="primary">查询</el-button>
  </template>
  <TableScrollWrap>
    <el-table stripe size="small">...</el-table>
  </TableScrollWrap>
  <template #footer>
    <AppPagination ... />
  </template>
</AliListPage>
```

- **一个主按钮**在标题行右侧；次要操作用 `text` 按钮放表格操作列
- 筛选区 **单行、灰底 `#filter`**，禁止与标题行之间再插空白 div

## 路由约定

| 类型 | 路径 | 说明 |
|------|------|------|
| Hub 根 | `/settings` | 默认重定向 `/settings/appearance` |
| 个人偏好 | `/settings/appearance` 等 | 静态子路由 |
| 系统管理 | `/settings/admin/*` | 静态子路由，组件仍在 `views/system/` |
| 兼容 | `/system/*` | 重定向到 `/settings/admin/*` |

导航权威定义见 `.cursor/rules/navigation-structure.mdc`。

## 自检清单

- [ ] 子页使用 `AliFormPanel` 或 `AliListPage`，未裸 `page-container`
- [ ] 无 `el-collapse` 作为默认说明入口
- [ ] 表格为 `size="small"` + `stripe`，行高 44px
- [ ] 左栏无边框，右栏无边框无阴影
- [ ] 侧栏 DB 仅 **设置中心** 一项可见（`sys_menu` id 30~38 `visible=false`）
- [ ] 新增 admin 子页已写入 `settingsHubNav.ts` + `settingsRoutes.js`

## 参考实现

- `views/settings/SettingsHubLayout.vue`
- `views/settings/SettingsAppearance.vue`
- `views/system/user/index.vue`
