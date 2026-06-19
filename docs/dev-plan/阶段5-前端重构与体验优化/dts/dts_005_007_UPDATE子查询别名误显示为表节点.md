# DTS005-007：UPDATE 子查询别名 s 误显示为表节点

> **阶段**：阶段 5  
> **状态**：已修复  
> **发现日期**：2026-06-19  

---

## 1. 现象

实时流图中出现 **`s` → `ads.shop_rank`** 的边，对应 SQL：

```sql
UPDATE ads.shop_rank SET gmv = s.total_gmv
FROM (SELECT ... FROM dws.trade_daily ...) s
WHERE ...
```

`s` 是子查询别名，不应作为物理表节点。

---

## 2. 根因

`JSqlParserAdapter.extractFromItem` 将子查询别名（`s`）登记为源表；`UpdateRule` 据此生成 `s.total_gmv → ads.shop_rank` 关系。

---

## 3. 修复

1. 子查询只提取内部真实表（`dws.trade_daily`），不登记别名
2. `UpdateRule` 将 SET 目标列与表达式列配对，子查询别名归并到物理源表
3. SQLGlot Sidecar UPDATE 逻辑同步修正
4. 实时分析 MD5 去重时 **刷新** 已有 analysis 的节点/关系（无需清库）

---

## 4. 验证

重启后端，等待 CDC 模拟器再次发送 UPDATE 样本，流图应显示 `dws.trade_daily → ads.shop_rank`，无 `s` 节点。
