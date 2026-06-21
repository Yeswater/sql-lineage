# DTS009-002：菜单管理 onDrop 非 async 导致页面编译失败

> **阶段**：阶段 9 — AI 工作区与 Prompt 工程
> **状态**：已修复
> **优先级**：P0 阻塞
> **发现日期**：2026-06-21
> **关联 US**：us_9_26
> **关联 DTS**：dts_009_001

## 1. 现象描述

- 访问菜单管理页（`/settings/admin/menu`）异常，页面无法加载
- `vite build` 报错：`Unexpected reserved word 'await'` at `menu/index.vue:319`

## 2. 复现步骤

1. 启动前端 dev 或执行 `npx vite build`
2. 懒加载 `views/system/menu/index.vue` 模块
3. Vue SFC 编译失败，路由组件无法渲染

## 3. 根因分析

- 拖拽排序 `onDrop` 为普通函数，内部使用 `await updateMenu(...)`
- JavaScript 语法要求 `await` 只能在 `async` 函数或模块顶层使用
- 编译失败导致菜单管理路由组件无法加载，表现为「访问异常」

## 4. 修复方案

- 将 `function onDrop` 改为 `async function onDrop`
- 方案类型：长期最优（单行语法修正）

## 5. 涉及文件

- `sql-lineage-web/src/views/system/menu/index.vue`

## 6. 验证标准

- `npx vite build` 成功
- `npx vitest run` 全部通过
- 菜单管理页可正常打开，拖拽排序可保存

## 7. 修复记录

- 2026-06-21：`onDrop` 声明为 `async function`
