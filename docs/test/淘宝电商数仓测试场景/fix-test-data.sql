-- ============================================================
-- 修复测试数据：补全 lineage_table_node 记录 + 真实 original_sql
-- 前置条件：已执行 insert-lineage-relations.sql
-- 用法：psql -d sql_lineage -f fix-test-data.sql
-- ============================================================

BEGIN;

-- ============================================================
-- 第一步：更新 original_sql 为真实 SQL
-- ============================================================

UPDATE lineage.lineage_analysis SET original_sql = 'INSERT INTO dwd.fact_order (
  order_id, user_id, user_name, shop_id, shop_name, prod_id, prod_name,
  cat_id, cat_name, brand, order_amt, discount_amt, pay_amt, cost_price
)
SELECT
  o.order_id, o.user_id, u.user_name, o.shop_id, s.shop_name,
  o.prod_id, p.prod_name, o.cat_id, c.cat_name, p.brand,
  o.order_amt, o.discount_amt, o.pay_amt, p.cost_price
FROM ods.orders o
LEFT JOIN ods.users u ON o.user_id = u.user_id
LEFT JOIN ods.shops s ON o.shop_id = s.shop_id
LEFT JOIN ods.products p ON o.prod_id = p.prod_id
LEFT JOIN ods.categories c ON o.cat_id = c.cat_id
WHERE o.is_deleted = 0' WHERE id = 1001;

UPDATE lineage.lineage_analysis SET original_sql = 'INSERT INTO dwd.fact_payment (
  pay_id, order_id, user_id, shop_id, pay_amt, pay_time
)
SELECT pay_id, order_id, user_id, shop_id, pay_amt, pay_time
FROM ods.payment
WHERE is_deleted = 0' WHERE id = 1002;

UPDATE lineage.lineage_analysis SET original_sql = 'INSERT INTO dwd.fact_refund (
  refund_id, order_id, refund_amt
)
SELECT refund_id, order_id, refund_amt
FROM ods.refund
WHERE is_deleted = 0' WHERE id = 1003;

UPDATE lineage.lineage_analysis SET original_sql = 'INSERT INTO dws.ws_order_daily (
  order_date, total_order_cnt, total_order_amt, total_pay_amt, total_user_cnt, total_shop_cnt
)
SELECT
  CAST(order_date AS DATE) AS order_date,
  COUNT(order_id)          AS total_order_cnt,
  SUM(order_amt)           AS total_order_amt,
  SUM(pay_amt)             AS total_pay_amt,
  COUNT(DISTINCT user_id)  AS total_user_cnt,
  COUNT(DISTINCT shop_id)  AS total_shop_cnt
FROM dwd.fact_order
GROUP BY CAST(order_date AS DATE)' WHERE id = 2001;

UPDATE lineage.lineage_analysis SET original_sql = 'INSERT INTO dws.ws_shop_daily (
  order_date, shop_id, pay_amt, refund_amt, commission_fee, promotion_fee
)
SELECT
  fo.order_date, fo.shop_id,
  SUM(fo.pay_amt)    AS pay_amt,
  SUM(r.refund_amt)  AS refund_amt,
  SUM(f.fee_amt)     AS commission_fee,
  SUM(f.fee_amt)     AS promotion_fee
FROM dwd.fact_order fo
LEFT JOIN ods.refund r  ON fo.order_id = r.order_id
LEFT JOIN ods.fees f    ON fo.order_id = f.order_id
GROUP BY fo.order_date, fo.shop_id' WHERE id = 2002;

UPDATE lineage.lineage_analysis SET original_sql = 'INSERT INTO dws.ws_finance_daily (
  accounting_date, shop_id, total_revenue, total_cost
)
SELECT
  fa.accounting_date, fa.shop_id,
  SUM(fa.amt)              AS total_revenue,
  SUM(fo.cost_price)       AS total_cost
FROM dwd.fact_accounting fa
LEFT JOIN dwd.fact_order fo ON fa.shop_id = fo.shop_id
GROUP BY fa.accounting_date, fa.shop_id' WHERE id = 2003;

UPDATE lineage.lineage_analysis SET original_sql = 'INSERT INTO dws.ws_finance_monthly (
  period_year, period_month, shop_id, total_revenue, total_cost
)
SELECT
  EXTRACT(YEAR  FROM accounting_date) AS period_year,
  EXTRACT(MONTH FROM accounting_date) AS period_month,
  shop_id,
  SUM(total_revenue) AS total_revenue,
  SUM(total_cost)    AS total_cost
FROM dws.ws_finance_daily
GROUP BY
  EXTRACT(YEAR  FROM accounting_date),
  EXTRACT(MONTH FROM accounting_date),
  shop_id' WHERE id = 2004;

UPDATE lineage.lineage_analysis SET original_sql = 'INSERT INTO ads.rpt_trade_analysis (
  report_date, total_order_cnt, paid_order_cnt, total_pay_amt
)
SELECT
  order_date          AS report_date,
  SUM(total_order_cnt) AS total_order_cnt,
  SUM(paid_order_cnt)  AS paid_order_cnt,
  SUM(total_pay_amt)   AS total_pay_amt
FROM dws.ws_order_daily
GROUP BY order_date' WHERE id = 3001;

UPDATE lineage.lineage_analysis SET original_sql = 'INSERT INTO ads.rpt_product_analysis (
  report_date, prod_id, pay_amt, refund_amt, sale_price, cost_price
)
SELECT
  wp.order_date  AS report_date,
  wp.prod_id,
  SUM(wp.pay_amt)    AS pay_amt,
  SUM(wp.refund_amt) AS refund_amt,
  dp.price           AS sale_price,
  dp.cost_price
FROM dws.ws_product_daily wp
LEFT JOIN dwd.dim_product dp ON wp.prod_id = dp.prod_id
GROUP BY wp.order_date, wp.prod_id, dp.price, dp.cost_price' WHERE id = 3002;

UPDATE lineage.lineage_analysis SET original_sql = 'INSERT INTO ads.rpt_profit_analysis (
  report_date, shop_id, total_revenue, total_fee, total_cost
)
SELECT
  wsd.order_date      AS report_date,
  wsd.shop_id,
  SUM(wsd.pay_amt)       AS total_revenue,
  SUM(wsd.commission_fee) AS total_fee,
  SUM(wfd.total_cost)     AS total_cost
FROM dws.ws_shop_daily wsd
LEFT JOIN dws.ws_finance_daily wfd
  ON wsd.order_date = wfd.accounting_date
  AND wsd.shop_id = wfd.shop_id
GROUP BY wsd.order_date, wsd.shop_id' WHERE id = 3003;

-- ============================================================
-- 第二步：插入 lineage_table_node 记录
-- ============================================================

-- Analysis 1001: ODS 5 源表 → DWD.fact_order
INSERT INTO lineage.lineage_table_node (analysis_id, table_name, node_type, columns, schema_name)
VALUES
(1001, 'ods.orders',     'source', 'order_id, user_id, shop_id, prod_id, cat_id, order_amt, discount_amt, pay_amt, is_deleted', 'ods'),
(1001, 'ods.users',      'source', 'user_id, user_name', 'ods'),
(1001, 'ods.shops',      'source', 'shop_id, shop_name', 'ods'),
(1001, 'ods.products',   'source', 'prod_id, prod_name, brand, cost_price', 'ods'),
(1001, 'ods.categories', 'source', 'cat_id, cat_name', 'ods'),
(1001, 'dwd.fact_order', 'target', 'order_id, user_id, user_name, shop_id, shop_name, prod_id, prod_name, cat_id, cat_name, brand, order_amt, discount_amt, pay_amt, cost_price', 'dwd');

-- Analysis 1002: ODS.payment → DWD.fact_payment
INSERT INTO lineage.lineage_table_node (analysis_id, table_name, node_type, columns, schema_name)
VALUES
(1002, 'ods.payment',       'source', 'pay_id, order_id, user_id, shop_id, pay_amt, pay_time, is_deleted', 'ods'),
(1002, 'dwd.fact_payment',  'target', 'pay_id, order_id, user_id, shop_id, pay_amt, pay_time', 'dwd');

-- Analysis 1003: ODS.refund → DWD.fact_refund
INSERT INTO lineage.lineage_table_node (analysis_id, table_name, node_type, columns, schema_name)
VALUES
(1003, 'ods.refund',       'source', 'refund_id, order_id, refund_amt', 'ods'),
(1003, 'dwd.fact_refund',  'target', 'refund_id, order_id, refund_amt', 'dwd');

-- Analysis 2001: DWD.fact_order → DWS.ws_order_daily
INSERT INTO lineage.lineage_table_node (analysis_id, table_name, node_type, columns, schema_name)
VALUES
(2001, 'dwd.fact_order',     'source', 'order_date, order_id, order_amt, pay_amt, user_id, shop_id', 'dwd'),
(2001, 'dws.ws_order_daily', 'target', 'order_date, total_order_cnt, total_order_amt, total_pay_amt, total_user_cnt, total_shop_cnt', 'dws');

-- Analysis 2002: DWD.fact_order + ODS.refund + ODS.fees → DWS.ws_shop_daily
INSERT INTO lineage.lineage_table_node (analysis_id, table_name, node_type, columns, schema_name)
VALUES
(2002, 'dwd.fact_order',   'source', 'order_date, shop_id, pay_amt', 'dwd'),
(2002, 'ods.refund',       'source', 'order_id, refund_amt', 'ods'),
(2002, 'ods.fees',         'source', 'order_id, fee_amt', 'ods'),
(2002, 'dws.ws_shop_daily','target', 'order_date, shop_id, pay_amt, refund_amt, commission_fee, promotion_fee', 'dws');

-- Analysis 2003: DWD.fact_accounting + DWD.fact_order → DWS.ws_finance_daily
INSERT INTO lineage.lineage_table_node (analysis_id, table_name, node_type, columns, schema_name)
VALUES
(2003, 'dwd.fact_accounting', 'source', 'accounting_date, shop_id, amt', 'dwd'),
(2003, 'dwd.fact_order',     'source', 'shop_id, cost_price', 'dwd'),
(2003, 'dws.ws_finance_daily','target', 'accounting_date, shop_id, total_revenue, total_cost', 'dws');

-- Analysis 2004: DWS.ws_finance_daily → DWS.ws_finance_monthly
INSERT INTO lineage.lineage_table_node (analysis_id, table_name, node_type, columns, schema_name)
VALUES
(2004, 'dws.ws_finance_daily',  'source', 'accounting_date, shop_id, total_revenue, total_cost', 'dws'),
(2004, 'dws.ws_finance_monthly','target', 'period_year, period_month, shop_id, total_revenue, total_cost', 'dws');

-- Analysis 3001: DWS.ws_order_daily → ADS.rpt_trade_analysis
INSERT INTO lineage.lineage_table_node (analysis_id, table_name, node_type, columns, schema_name)
VALUES
(3001, 'dws.ws_order_daily',     'source', 'order_date, total_order_cnt, paid_order_cnt, total_pay_amt', 'dws'),
(3001, 'ads.rpt_trade_analysis', 'target', 'report_date, total_order_cnt, paid_order_cnt, total_pay_amt', 'ads');

-- Analysis 3002: DWS.ws_product_daily + DWD.dim_product → ADS.rpt_product_analysis
INSERT INTO lineage.lineage_table_node (analysis_id, table_name, node_type, columns, schema_name)
VALUES
(3002, 'dws.ws_product_daily', 'source', 'order_date, prod_id, pay_amt, refund_amt', 'dws'),
(3002, 'dwd.dim_product',     'source', 'prod_id, price, cost_price', 'dwd'),
(3002, 'ads.rpt_product_analysis','target', 'report_date, prod_id, pay_amt, refund_amt, sale_price, cost_price', 'ads');

-- Analysis 3003: DWS.ws_shop_daily + DWS.ws_finance_daily → ADS.rpt_profit_analysis
INSERT INTO lineage.lineage_table_node (analysis_id, table_name, node_type, columns, schema_name)
VALUES
(3003, 'dws.ws_shop_daily',     'source', 'order_date, shop_id, pay_amt, commission_fee', 'dws'),
(3003, 'dws.ws_finance_daily',  'source', 'accounting_date, shop_id, total_cost', 'dws'),
(3003, 'ads.rpt_profit_analysis','target', 'report_date, shop_id, total_revenue, total_fee, total_cost', 'ads');

COMMIT;
