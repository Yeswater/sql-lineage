-- ============================================================
-- 第二阶段测试数据：插入 Analysis + Relation 记录
-- ============================================================
-- 先插入 lineage_analysis 记录（满足外键约束）

INSERT INTO lineage.lineage_analysis (id, original_sql, summary, sql_type, analyze_mode, confidence, parse_source, datasource_id)
VALUES
(1001, 'INSERT INTO dwd.fact_order (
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
WHERE o.is_deleted = 0', '订单明细事实表 ETL', 'INSERT_SELECT', 'HYBRID', 'HIGH', 'PARSER', 1),
(1002, 'INSERT INTO dwd.fact_payment (
  pay_id, order_id, user_id, shop_id, pay_amt, pay_time
)
SELECT pay_id, order_id, user_id, shop_id, pay_amt, pay_time
FROM ods.payment
WHERE is_deleted = 0', '支付事实表 ETL', 'INSERT_SELECT', 'HYBRID', 'HIGH', 'PARSER', 1),
(1003, 'INSERT INTO dwd.fact_refund (
  refund_id, order_id, refund_amt
)
SELECT refund_id, order_id, refund_amt
FROM ods.refund
WHERE is_deleted = 0', '退款事实表 ETL', 'INSERT_SELECT', 'HYBRID', 'HIGH', 'PARSER', 1),
(2001, 'INSERT INTO dws.ws_order_daily (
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
GROUP BY CAST(order_date AS DATE)', '订单日汇总 ETL', 'INSERT_SELECT', 'HYBRID', 'HIGH', 'PARSER', 1),
(2002, 'INSERT INTO dws.ws_shop_daily (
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
GROUP BY fo.order_date, fo.shop_id', '店铺日汇总 ETL', 'INSERT_SELECT', 'HYBRID', 'HIGH', 'PARSER', 1),
(2003, 'INSERT INTO dws.ws_finance_daily (
  accounting_date, shop_id, total_revenue, total_cost
)
SELECT
  fa.accounting_date, fa.shop_id,
  SUM(fa.amt)              AS total_revenue,
  SUM(fo.cost_price)       AS total_cost
FROM dwd.fact_accounting fa
LEFT JOIN dwd.fact_order fo ON fa.shop_id = fo.shop_id
GROUP BY fa.accounting_date, fa.shop_id', '财务日汇总 ETL', 'INSERT_SELECT', 'HYBRID', 'HIGH', 'PARSER', 1),
(2004, 'INSERT INTO dws.ws_finance_monthly (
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
  shop_id', '财务月汇总 ETL', 'INSERT_SELECT', 'HYBRID', 'HIGH', 'PARSER', 1),
(3001, 'INSERT INTO ads.rpt_trade_analysis (
  report_date, total_order_cnt, paid_order_cnt, total_pay_amt
)
SELECT
  order_date          AS report_date,
  SUM(total_order_cnt) AS total_order_cnt,
  SUM(paid_order_cnt)  AS paid_order_cnt,
  SUM(total_pay_amt)   AS total_pay_amt
FROM dws.ws_order_daily
GROUP BY order_date', '交易分析报表 ETL', 'INSERT_SELECT', 'HYBRID', 'HIGH', 'PARSER', 1),
(3002, 'INSERT INTO ads.rpt_product_analysis (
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
GROUP BY wp.order_date, wp.prod_id, dp.price, dp.cost_price', '商品分析报表 ETL', 'INSERT_SELECT', 'HYBRID', 'HIGH', 'PARSER', 1),
(3003, 'INSERT INTO ads.rpt_profit_analysis (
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
GROUP BY wsd.order_date, wsd.shop_id', '利润分析报表 ETL', 'INSERT_SELECT', 'HYBRID', 'HIGH', 'PARSER', 1);

-- 然后插入 lineage_relation 记录

-- ETL 1: ODS → DWD (orders + users + shops + products + categories → fact_order)
INSERT INTO lineage.lineage_relation (analysis_id, source_table, source_column, target_table, target_column, relation_type, parse_source, confidence)
VALUES
(1001, 'ods.orders', 'order_id', 'dwd.fact_order', 'order_id', 'INSERT_SELECT', 'PARSER', 0.95),
(1001, 'ods.orders', 'user_id', 'dwd.fact_order', 'user_id', 'INSERT_SELECT', 'PARSER', 0.95),
(1001, 'ods.users', 'user_name', 'dwd.fact_order', 'user_name', 'INSERT_SELECT', 'PARSER', 0.90),
(1001, 'ods.orders', 'shop_id', 'dwd.fact_order', 'shop_id', 'INSERT_SELECT', 'PARSER', 0.95),
(1001, 'ods.shops', 'shop_name', 'dwd.fact_order', 'shop_name', 'INSERT_SELECT', 'PARSER', 0.90),
(1001, 'ods.orders', 'prod_id', 'dwd.fact_order', 'prod_id', 'INSERT_SELECT', 'PARSER', 0.95),
(1001, 'ods.products', 'prod_name', 'dwd.fact_order', 'prod_name', 'INSERT_SELECT', 'PARSER', 0.90),
(1001, 'ods.orders', 'cat_id', 'dwd.fact_order', 'cat_id', 'INSERT_SELECT', 'PARSER', 0.95),
(1001, 'ods.categories', 'cat_name', 'dwd.fact_order', 'cat_name', 'INSERT_SELECT', 'PARSER', 0.90),
(1001, 'ods.products', 'brand', 'dwd.fact_order', 'brand', 'INSERT_SELECT', 'PARSER', 0.90),
(1001, 'ods.orders', 'order_amt', 'dwd.fact_order', 'order_amt', 'INSERT_SELECT', 'PARSER', 0.95),
(1001, 'ods.orders', 'discount_amt', 'dwd.fact_order', 'discount_amt', 'INSERT_SELECT', 'PARSER', 0.95),
(1001, 'ods.orders', 'pay_amt', 'dwd.fact_order', 'pay_amt', 'INSERT_SELECT', 'PARSER', 0.95),
(1001, 'ods.products', 'cost_price', 'dwd.fact_order', 'cost_price', 'INSERT_SELECT', 'PARSER', 0.90);

-- ETL 2: ODS.payment → DWD.fact_payment
INSERT INTO lineage.lineage_relation (analysis_id, source_table, source_column, target_table, target_column, relation_type, parse_source, confidence)
VALUES
(1002, 'ods.payment', 'pay_id', 'dwd.fact_payment', 'pay_id', 'INSERT_SELECT', 'PARSER', 0.95),
(1002, 'ods.payment', 'order_id', 'dwd.fact_payment', 'order_id', 'INSERT_SELECT', 'PARSER', 0.95),
(1002, 'ods.payment', 'user_id', 'dwd.fact_payment', 'user_id', 'INSERT_SELECT', 'PARSER', 0.95),
(1002, 'ods.payment', 'shop_id', 'dwd.fact_payment', 'shop_id', 'INSERT_SELECT', 'PARSER', 0.95),
(1002, 'ods.payment', 'pay_amt', 'dwd.fact_payment', 'pay_amt', 'INSERT_SELECT', 'PARSER', 0.95),
(1002, 'ods.payment', 'pay_time', 'dwd.fact_payment', 'pay_time', 'INSERT_SELECT', 'PARSER', 0.95);

-- ETL 3: ODS.refund → DWD.fact_refund
INSERT INTO lineage.lineage_relation (analysis_id, source_table, source_column, target_table, target_column, relation_type, parse_source, confidence)
VALUES
(1003, 'ods.refund', 'refund_id', 'dwd.fact_refund', 'refund_id', 'INSERT_SELECT', 'PARSER', 0.95),
(1003, 'ods.refund', 'order_id', 'dwd.fact_refund', 'order_id', 'INSERT_SELECT', 'PARSER', 0.95),
(1003, 'ods.refund', 'refund_amt', 'dwd.fact_refund', 'refund_amt', 'INSERT_SELECT', 'PARSER', 0.95);

-- ETL 8: DWD.fact_order → DWS.ws_order_daily
INSERT INTO lineage.lineage_relation (analysis_id, source_table, source_column, target_table, target_column, relation_type, parse_source, confidence)
VALUES
(2001, 'dwd.fact_order', 'order_date', 'dws.ws_order_daily', 'order_date', 'INSERT_SELECT', 'PARSER', 0.95),
(2001, 'dwd.fact_order', 'order_id', 'dws.ws_order_daily', 'total_order_cnt', 'INSERT_SELECT', 'PARSER', 0.90),
(2001, 'dwd.fact_order', 'order_amt', 'dws.ws_order_daily', 'total_order_amt', 'INSERT_SELECT', 'PARSER', 0.90),
(2001, 'dwd.fact_order', 'pay_amt', 'dws.ws_order_daily', 'total_pay_amt', 'INSERT_SELECT', 'PARSER', 0.90),
(2001, 'dwd.fact_order', 'user_id', 'dws.ws_order_daily', 'total_user_cnt', 'INSERT_SELECT', 'PARSER', 0.85),
(2001, 'dwd.fact_order', 'shop_id', 'dws.ws_order_daily', 'total_shop_cnt', 'INSERT_SELECT', 'PARSER', 0.85);

-- ETL 10: DWD.fact_order + ODS.refund + ODS.fees → DWS.ws_shop_daily
INSERT INTO lineage.lineage_relation (analysis_id, source_table, source_column, target_table, target_column, relation_type, parse_source, confidence)
VALUES
(2002, 'dwd.fact_order', 'order_date', 'dws.ws_shop_daily', 'order_date', 'INSERT_SELECT', 'PARSER', 0.95),
(2002, 'dwd.fact_order', 'shop_id', 'dws.ws_shop_daily', 'shop_id', 'INSERT_SELECT', 'PARSER', 0.95),
(2002, 'dwd.fact_order', 'pay_amt', 'dws.ws_shop_daily', 'pay_amt', 'INSERT_SELECT', 'PARSER', 0.95),
(2002, 'ods.refund', 'refund_amt', 'dws.ws_shop_daily', 'refund_amt', 'INSERT_SELECT', 'PARSER', 0.90),
(2002, 'ods.fees', 'fee_amt', 'dws.ws_shop_daily', 'commission_fee', 'INSERT_SELECT', 'PARSER', 0.85),
(2002, 'ods.fees', 'fee_amt', 'dws.ws_shop_daily', 'promotion_fee', 'INSERT_SELECT', 'PARSER', 0.85);

-- ETL 12: DWD.fact_accounting + ODS.shops + DWD.fact_order → DWS.ws_finance_daily
INSERT INTO lineage.lineage_relation (analysis_id, source_table, source_column, target_table, target_column, relation_type, parse_source, confidence)
VALUES
(2003, 'dwd.fact_accounting', 'accounting_date', 'dws.ws_finance_daily', 'accounting_date', 'INSERT_SELECT', 'PARSER', 0.95),
(2003, 'dwd.fact_accounting', 'shop_id', 'dws.ws_finance_daily', 'shop_id', 'INSERT_SELECT', 'PARSER', 0.95),
(2003, 'dwd.fact_accounting', 'amt', 'dws.ws_finance_daily', 'total_revenue', 'INSERT_SELECT', 'PARSER', 0.85),
(2003, 'dwd.fact_order', 'cost_price', 'dws.ws_finance_daily', 'total_cost', 'INSERT_SELECT', 'PARSER', 0.85);

-- ETL 13: DWS.ws_finance_daily → DWS.ws_finance_monthly
INSERT INTO lineage.lineage_relation (analysis_id, source_table, source_column, target_table, target_column, relation_type, parse_source, confidence)
VALUES
(2004, 'dws.ws_finance_daily', 'accounting_date', 'dws.ws_finance_monthly', 'period_year', 'INSERT_SELECT', 'PARSER', 0.90),
(2004, 'dws.ws_finance_daily', 'accounting_date', 'dws.ws_finance_monthly', 'period_month', 'INSERT_SELECT', 'PARSER', 0.90),
(2004, 'dws.ws_finance_daily', 'shop_id', 'dws.ws_finance_monthly', 'shop_id', 'INSERT_SELECT', 'PARSER', 0.95),
(2004, 'dws.ws_finance_daily', 'total_revenue', 'dws.ws_finance_monthly', 'total_revenue', 'INSERT_SELECT', 'PARSER', 0.95);

-- ETL 14: DWS → ADS.rpt_trade_analysis
INSERT INTO lineage.lineage_relation (analysis_id, source_table, source_column, target_table, target_column, relation_type, parse_source, confidence)
VALUES
(3001, 'dws.ws_order_daily', 'order_date', 'ads.rpt_trade_analysis', 'report_date', 'INSERT_SELECT', 'PARSER', 0.95),
(3001, 'dws.ws_order_daily', 'total_order_cnt', 'ads.rpt_trade_analysis', 'total_order_cnt', 'INSERT_SELECT', 'PARSER', 0.95),
(3001, 'dws.ws_order_daily', 'paid_order_cnt', 'ads.rpt_trade_analysis', 'paid_order_cnt', 'INSERT_SELECT', 'PARSER', 0.95),
(3001, 'dws.ws_order_daily', 'total_pay_amt', 'ads.rpt_trade_analysis', 'total_pay_amt', 'INSERT_SELECT', 'PARSER', 0.95);

-- ETL 15: DWS.ws_product_daily + DWD.dim_product → ADS.rpt_product_analysis
INSERT INTO lineage.lineage_relation (analysis_id, source_table, source_column, target_table, target_column, relation_type, parse_source, confidence)
VALUES
(3002, 'dws.ws_product_daily', 'order_date', 'ads.rpt_product_analysis', 'report_date', 'INSERT_SELECT', 'PARSER', 0.95),
(3002, 'dws.ws_product_daily', 'prod_id', 'ads.rpt_product_analysis', 'prod_id', 'INSERT_SELECT', 'PARSER', 0.95),
(3002, 'dws.ws_product_daily', 'pay_amt', 'ads.rpt_product_analysis', 'pay_amt', 'INSERT_SELECT', 'PARSER', 0.95),
(3002, 'dws.ws_product_daily', 'refund_amt', 'ads.rpt_product_analysis', 'refund_amt', 'INSERT_SELECT', 'PARSER', 0.95),
(3002, 'dwd.dim_product', 'price', 'ads.rpt_product_analysis', 'sale_price', 'INSERT_SELECT', 'PARSER', 0.90),
(3002, 'dwd.dim_product', 'cost_price', 'ads.rpt_product_analysis', 'cost_price', 'INSERT_SELECT', 'PARSER', 0.90);

-- ETL 17: DWS.ws_shop_daily + DWS.ws_finance_daily → ADS.rpt_profit_analysis
INSERT INTO lineage.lineage_relation (analysis_id, source_table, source_column, target_table, target_column, relation_type, parse_source, confidence)
VALUES
(3003, 'dws.ws_shop_daily', 'order_date', 'ads.rpt_profit_analysis', 'report_date', 'INSERT_SELECT', 'PARSER', 0.95),
(3003, 'dws.ws_shop_daily', 'shop_id', 'ads.rpt_profit_analysis', 'shop_id', 'INSERT_SELECT', 'PARSER', 0.95),
(3003, 'dws.ws_shop_daily', 'pay_amt', 'ads.rpt_profit_analysis', 'total_revenue', 'INSERT_SELECT', 'PARSER', 0.95),
(3003, 'dws.ws_shop_daily', 'commission_fee', 'ads.rpt_profit_analysis', 'total_fee', 'INSERT_SELECT', 'PARSER', 0.90),
(3003, 'dws.ws_finance_daily', 'total_cost', 'ads.rpt_profit_analysis', 'total_cost', 'INSERT_SELECT', 'PARSER', 0.90);

-- ============================================================
-- 第三步：插入 lineage_table_node 记录（表节点）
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
