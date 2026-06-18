-- ============================================================
-- 淘宝电商数仓测试场景 —— ETL：DWS → ADS
-- 层间转换：报表宽表加工，多源汇总、比率计算
-- 复杂度：L3（聚合）+ L5（CTE 取新用户）+ L8（比率、金额计算）
-- ============================================================

-- ============================================================
-- ETL 14：DWS.ws_order_daily + DWS.ws_finance_daily + DWS.ws_user_daily
--        → ADS.rpt_trade_analysis（交易分析报表）
-- 说明：3 个汇总表 LEFT JOIN，拼装宽表
--        含新用户识别（首次下单用户数）
-- 血缘复杂度：L4（多表 JOIN）+ L5（CTE 新用户）+ L8（退款率/客单价计算）
-- ============================================================
WITH first_order AS (
    SELECT
        user_id,
        MIN(order_date) AS first_order_date
    FROM dwd.fact_order
    GROUP BY user_id
),
daily_new_users AS (
    SELECT
        fo.order_date,
        COUNT(DISTINCT fo.user_id) AS new_user_cnt
    FROM dwd.fact_order fo
    INNER JOIN first_order fu
        ON fo.user_id = fu.user_id
        AND fo.order_date = fu.first_order_date
    GROUP BY fo.order_date
)
INSERT INTO ads.rpt_trade_analysis (
    report_date,
    total_order_cnt, paid_order_cnt, paid_rate,
    confirmed_cnt, closed_cnt,
    refund_cnt, refund_rate,
    total_order_amt, total_pay_amt, total_refund_amt, total_discount_amt,
    total_user_cnt, total_new_user_cnt,
    avg_order_amt, avg_user_order_cnt
)
SELECT
    wod.order_date,
    wod.total_order_cnt,
    wod.paid_order_cnt,
    CASE
        WHEN wod.total_order_cnt > 0
        THEN ROUND(wod.paid_order_cnt::NUMERIC / wod.total_order_cnt, 4)
        ELSE 0
    END                                            AS paid_rate,
    wod.confirmed_cnt,
    wod.closed_cnt,
    COALESCE(wfd.refund_cnt, 0)                    AS refund_cnt,
    CASE
        WHEN wod.paid_order_cnt > 0
        THEN ROUND(COALESCE(wfd.refund_cnt, 0)::NUMERIC / wod.paid_order_cnt, 4)
        ELSE 0
    END                                            AS refund_rate,
    wod.total_order_amt,
    wod.total_pay_amt,
    COALESCE(wfd.total_refund_amt, 0)             AS total_refund_amt,
    wod.total_discount_amt,
    wod.total_user_cnt,
    COALESCE(dnu.new_user_cnt, 0)                  AS total_new_user_cnt,
    wod.avg_order_amt,
    CASE
        WHEN wod.total_user_cnt > 0
        THEN ROUND(wod.total_order_cnt::NUMERIC / wod.total_user_cnt, 4)
        ELSE 0
    END                                            AS avg_user_order_cnt
FROM dws.ws_order_daily wod
LEFT JOIN (
    SELECT
        report_date,
        COUNT(1)                     AS refund_cnt,
        SUM(total_refund)           AS total_refund_amt
    FROM ads.rpt_trade_analysis
    GROUP BY report_date
) wfd ON wod.order_date = wfd.report_date
LEFT JOIN daily_new_users dnu ON wod.order_date = dnu.order_date
ORDER BY wod.order_date;


-- ============================================================
-- ETL 15：DWS.ws_product_daily + DWD.dim_product
--        → ADS.rpt_product_analysis（商品分析报表）
-- 说明：商品日汇总 LEFT JOIN 商品维表获取成本和售价
--        计算利润指标
-- 血缘复杂度：L4（多表 JOIN）+ L8（利润/利润率计算）
-- ============================================================
INSERT INTO ads.rpt_product_analysis (
    report_date, prod_id, prod_name, cat_id, cat_name,
    shop_id, shop_name,
    order_cnt, order_user_cnt, order_amt, pay_amt,
    refund_amt, refund_rate,
    sale_price, cost_price, profit_amt, profit_rate
)
SELECT
    wpd.order_date,
    wpd.prod_id,
    wpd.prod_name,
    wpd.cat_id,
    wpd.cat_name,
    wpd.shop_id,
    wpd.shop_name,
    wpd.order_cnt,
    wpd.order_user_cnt,
    wpd.order_amt,
    wpd.pay_amt,
    wpd.refund_amt,
    CASE
        WHEN wpd.order_cnt > 0
        THEN ROUND(wpd.refund_cnt::NUMERIC / wpd.order_cnt, 4)
        ELSE 0
    END                                          AS refund_rate,
    dp.price                                     AS sale_price,
    dp.cost_price,
    -- 利润 = 实付 - 退款 - 成本
    wpd.pay_amt - wpd.refund_amt - COALESCE(dp.cost_price * wpd.order_cnt, 0) AS profit_amt,
    CASE
        WHEN wpd.pay_amt > 0
        THEN ROUND(
            (wpd.pay_amt - wpd.refund_amt - COALESCE(dp.cost_price * wpd.order_cnt, 0))
            / wpd.pay_amt, 4)
        ELSE 0
    END                                          AS profit_rate
FROM dws.ws_product_daily wpd
LEFT JOIN dwd.dim_product dp
    ON wpd.prod_id = dp.prod_id
    AND dp.expiry_date IS NULL
ORDER BY wpd.order_date, wpd.prod_id;


-- ============================================================
-- ETL 16：DWS.ws_finance_daily + DWS.ws_finance_monthly
--        → ADS.rpt_finance_report（财务报表）
-- 说明：全平台财务汇总，日粒度，含结算跟踪
-- 血缘复杂度：L4（多表 JOIN）+ L5（CTE）+ L8（毛利率/净利率）
-- ============================================================
WITH daily_summary AS (
    SELECT
        accounting_date,
        COALESCE(SUM(total_revenue), 0)     AS total_revenue,
        COALESCE(SUM(total_refund), 0)      AS total_refund,
        COALESCE(SUM(total_commission), 0)  AS total_commission,
        COALESCE(SUM(total_promotion), 0)   AS total_promotion,
        COALESCE(SUM(total_other_fee), 0)   AS total_other_fee,
        COALESCE(SUM(total_cost), 0)        AS total_cost,
        COALESCE(SUM(gross_profit), 0)      AS gross_profit,
        COALESCE(SUM(net_profit), 0)        AS net_profit
    FROM dws.ws_finance_daily
    GROUP BY accounting_date
)
INSERT INTO ads.rpt_finance_report (
    report_date,
    total_revenue, total_refund, net_revenue,
    total_commission, total_promotion, total_other_fee,
    total_cost, gross_profit, gross_margin,
    net_profit, net_margin,
    settled_amt, pending_settle_amt
)
SELECT
    ds.accounting_date,
    ds.total_revenue,
    ds.total_refund,
    ds.total_revenue - ds.total_refund                                           AS net_revenue,
    ds.total_commission,
    ds.total_promotion,
    ds.total_other_fee,
    ds.total_cost,
    ds.gross_profit,
    CASE
        WHEN ds.total_revenue > 0
        THEN ROUND(ds.gross_profit / NULLIF(ds.total_revenue, 0), 4)
        ELSE 0
    END                                                                          AS gross_margin,
    ds.net_profit,
    CASE
        WHEN ds.total_revenue > 0
        THEN ROUND(ds.net_profit / NULLIF(ds.total_revenue, 0), 4)
        ELSE 0
    END                                                                          AS net_margin,
    COALESCE(wfm.settled_amt, 0)                                                AS settled_amt,
    ds.net_profit - COALESCE(wfm.settled_amt, 0)                                AS pending_settle_amt
FROM daily_summary ds
LEFT JOIN (
    SELECT
        MAKE_DATE(period_year, period_month, 1) AS month_start,
        MAX(settled_amt)                         AS settled_amt
    FROM dws.ws_finance_monthly
    GROUP BY period_year, period_month
) wfm ON ds.accounting_date >= wfm.month_start
    AND ds.accounting_date < (wfm.month_start + INTERVAL '1 month')::DATE
ORDER BY ds.accounting_date;


-- ============================================================
-- ETL 17：DWS.ws_shop_daily + DWS.ws_finance_daily
--        → ADS.rpt_profit_analysis（利润分析报表）
-- 说明：店铺维度的日利润分析宽表
-- 血缘复杂度：L4（多表 JOIN）+ L8（多指标计算）
-- ============================================================
INSERT INTO ads.rpt_profit_analysis (
    report_date, shop_id, shop_name,
    order_cnt, total_revenue, total_cost,
    gross_profit, gross_margin,
    total_fee, net_profit, net_margin,
    profit_per_order
)
SELECT
    wsd.order_date,
    wsd.shop_id,
    MAX(wsd.shop_name)                         AS shop_name,
    COALESCE(SUM(wsd.order_cnt), 0)            AS order_cnt,
    COALESCE(SUM(wsd.pay_amt), 0)              AS total_revenue,
    COALESCE(SUM(wfd.total_cost), 0)           AS total_cost,
    -- 毛利润
    COALESCE(SUM(wsd.pay_amt), 0)
    - COALESCE(SUM(wsd.refund_amt), 0)
    - COALESCE(SUM(wfd.total_cost), 0)          AS gross_profit,
    -- 毛利率
    CASE
        WHEN COALESCE(SUM(wsd.pay_amt), 0) > 0
        THEN ROUND(
            (COALESCE(SUM(wsd.pay_amt), 0)
            - COALESCE(SUM(wsd.refund_amt), 0)
            - COALESCE(SUM(wfd.total_cost), 0))
            / NULLIF(SUM(wsd.pay_amt), 0), 4)
        ELSE 0
    END                                         AS gross_margin,
    -- 总费用 = 佣金 + 推广 + 其他
    COALESCE(SUM(wsd.commission_fee), 0)
    + COALESCE(SUM(wsd.promotion_fee), 0)
    + COALESCE(SUM(wsd.other_fee), 0)           AS total_fee,
    -- 净利润 = 毛利润 - 费用
    COALESCE(SUM(wsd.pay_amt), 0)
    - COALESCE(SUM(wsd.refund_amt), 0)
    - COALESCE(SUM(wfd.total_cost), 0)
    - COALESCE(SUM(wsd.commission_fee), 0)
    - COALESCE(SUM(wsd.promotion_fee), 0)
    - COALESCE(SUM(wsd.other_fee), 0)           AS net_profit,
    -- 净利率
    CASE
        WHEN COALESCE(SUM(wsd.pay_amt), 0) > 0
        THEN ROUND(
            (COALESCE(SUM(wsd.pay_amt), 0)
            - COALESCE(SUM(wsd.refund_amt), 0)
            - COALESCE(SUM(wfd.total_cost), 0)
            - COALESCE(SUM(wsd.commission_fee), 0)
            - COALESCE(SUM(wsd.promotion_fee), 0)
            - COALESCE(SUM(wsd.other_fee), 0))
            / NULLIF(SUM(wsd.pay_amt), 0), 4)
        ELSE 0
    END                                         AS net_margin,
    -- 单均利润
    CASE
        WHEN COALESCE(SUM(wsd.order_cnt), 0) > 0
        THEN ROUND(
            (COALESCE(SUM(wsd.pay_amt), 0)
            - COALESCE(SUM(wsd.refund_amt), 0)
            - COALESCE(SUM(wfd.total_cost), 0)
            - COALESCE(SUM(wsd.commission_fee), 0)
            - COALESCE(SUM(wsd.promotion_fee), 0)
            - COALESCE(SUM(wsd.other_fee), 0))
            / SUM(wsd.order_cnt), 2)
        ELSE 0
    END                                         AS profit_per_order
FROM dws.ws_shop_daily wsd
LEFT JOIN dws.ws_finance_daily wfd
    ON wsd.shop_id = wfd.shop_id
    AND wsd.order_date = wfd.accounting_date
GROUP BY wsd.order_date, wsd.shop_id
ORDER BY wsd.order_date, wsd.shop_id;
