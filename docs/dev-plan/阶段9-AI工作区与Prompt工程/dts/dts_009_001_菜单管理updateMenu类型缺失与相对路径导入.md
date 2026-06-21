# DTS009-001：菜单管理 updateMenu 类型缺失与相对路径导入

> **阶段**：阶段 9 — AI 工作区与 Prompt 工程
> **状态**：已修复
> **优先级**：P1 功能异常
> **发现日期**：2026-06-21
> **关联 US**：us_9_26

## 1. 现象描述

- `sql-lineage-web/src/views/system/menu/index.vue` 拖拽排序保存时，`updateMenu(u.id, { orderNum: u.orderNum })` 传入不完整对象
- 所有 import 使用深相对路径（`../../../shared/permission`），未统一为 `@/` 别名

## 2. 复现步骤

1. 打开菜单管理页
2. 拖拽任一菜单行到新位置
3. 触发排序保存逻辑 → 传入 `{ orderNum }` 而非完整 `SysMenu` 对象

## 3. 根因分析

- `updateMenu` API 签名定义为 `(id: number, data: SysMenu)`，其中 `SysMenu.menuName` 为必填字段
- 拖拽保存仅传入 `{ orderNum: u.orderNum }`，缺少 `menuName`，触发 TypeScript 类型错误（编译时即可发现）
- 文件内 import 风格与项目约定（`@/` 别名）不一致

## 4. 修复方案

- 将 `updateMenu` 第二个参数类型改为 `Partial<SysMenu>`，兼容部分字段更新
- 将 `menu/index.vue` 中所有 `../../../` 相对路径替换为 `@/` 别名导入

## 5. 涉及文件

- `sql-lineage-web/src/api/system.ts` — `updateMenu` 类型签名
- `sql-lineage-web/src/views/system/menu/index.vue` — 导入路径

## 6. 验证标准

- `npx vitest run` 编译通过，无类型错误
- 菜单管理页：新增/编辑保存正常、拖拽排序保存正常
- 其他调用 `updateMenu` 的代码不受影响

## 7. 修复记录

- 2026-06-21：`updateMenu` 改为 `Partial<SysMenu>`，所有 import 改为 `@/` 别名；vitest 27 文件 85 用例全部通过
- 提交：`3c27121`
