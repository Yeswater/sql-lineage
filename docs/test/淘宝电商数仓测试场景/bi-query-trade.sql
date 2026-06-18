-- ============================================================
-- 淘宝电商数仓测试场景 —— BI 查询：交易分析
-- 来源：ADS 应用层 + DWS 汇总层
-- 用途：模拟 BI 报表查询，验证血缘分析工具的跨层追踪能力
-- 复杂度：L3（聚合）+ L6（窗口函数 RANK/LAG）+ L7（CASE WHEN）
-- ============================================================

-- ============================================================
-- BIQ 1：交易趋势日报
-- 说明：查询最近 30 天的核心交易指标，含环比变化
-- 血缘来源：ADS.rpt_trade_analysis
-- 血缘复杂度：L1（SELECT 单表）+ L6（LAG 窗口函数环比）
-- ============================================================
SELECT
    report_date,
    total_order_cnt,
    paid_order_cnt,
    paid_rate,
    total_pay_amt,
    total_refund_amt,
    refund_rate,
    total_user_cnt,
    avg_order_amt,
    -- 环比：今日指标 / 昨日指标 - 1
    LAG(total_pay_amt, 1) OVER (ORDER BY report_date) AS prev_day_pay_amt,
    CASE
        WHEN LAG(total_pay_amt, 1) OVER (ORDER BY report_date) > 0
        THEN ROUND(
            (total_pay_amt - LAG(total_pay_amt, 1) OVER (ORDER BY report_date))
            / LAG(total_pay_amt, 1) OVER (ORDER BY report_date) * 100, 2
        )
        ELSE NULL
    END                                                AS pay_amt_growth_rate
FROM ads.rpt_trade_analysis
WHERE report_date >= CURRENT_DATE - INTERVAL '30 days'
ORDER BY report_date DESC;


-- ============================================================
-- BIQ 2：Top 20 热销商品
-- 说明：近 7 天销量最高的商品排名
-- 血缘来源：ADS.rpt_product_analysis
-- 血缘复杂度：L1（SELECT 单表）+ L6（RANK 窗口函数）
-- ============================================================
SELECT
    RANK() OVER (ORDER BY order_cnt DESC)   AS rank_no,
    prod_name,
    cat_name,
    shop_name,
    order_cnt,
    order_amt,
    pay_amt,
    refund_rate,
    sale_price,
    cost_price,
    profit_amt,
    profit_rate
FROM ads.rpt_product_analysis
WHERE report_date >= CURRENT_DATE - INTERVAL '7 days'
ORDER BY order_cnt DESC
LIMIT 20;


-- ============================================================
-- BIQ 3：类目销售排行
-- 说明：按类目维度汇总销售额和增长率
-- 血缘来源：ADS.rpt_product_analysis
-- 血缘复杂度：L3（GROUP BY 聚合）+ L6（窗口函数）
-- ============================================================
SELECT
    rpa.cat_name,
    COUNT(DISTINCT rpa.prod_id)        AS prod_cnt,
    COUNT(DISTINCT rpa.shop_id)        AS shop_cnt,
    SUM(rpa.order_cnt)                 AS total_order_cnt,
    SUM(rpa.pay_amt)                   AS total_pay_amt,
    SUM(rpa.profit_amt)                AS total_profit_amt,
    AVG(rpa.profit_rate)               AS avg_profit_rate,
    RANK() OVER (ORDER BY SUM(rpa.pay_amt) DESC) AS rank_no
FROM ads.rpt_product_analysis rpa
WHERE rpa.report_date >= CURRENT_DATE - INTERVAL '30 days'
GROUP BY rpa.cat_name
ORDER BY total_pay_amt DESC
LIMIT 10;


-- ============================================================
-- BIQ 4：店铺经营健康看板（T+1 日报）
-- 说明：店铺维度的综合经营指标，含多表关联
-- 血缘来源：DWS.ws_shop_daily + ADS.rpt_profit_analysis
-- 血缘复杂度：L4（多表 JOIN）+ L6（日期排序窗口）
-- ============================================================
SELECT
    rpa.shop_name,
    rpa.report_date,
    rpa.order_cnt,
    rpa.total_revenue,
    rpa.total_cost,
    rpa.gross_profit,
    rpa.gross_margin,
    rpa.net_profit,
    rpa.net_margin,
    rpa.profit_per_order,
    wsd.commission_fee,
    wsd.promotion_fee,
    -- 费用占比
    CASE
        WHEN rpa.total_revenue > 0
        THEN ROUND((wsd.commission_fee + wsd.promotion_fee) / rpa.total_revenue, 4)
        ELSE 0
    END                                         AS fee_ratio,
    -- 店铺昨日排名变化
    RANK() OVER (PARTITION BY rpa.report_date ORDER BY rpa.net_profit DESC) AS rank_today
FROM ads.rpt_profit_analysis rpa
LEFT JOIN dws.ws_shop_daily wsd
    ON rpa.shop_id = wsd.shop_id
    AND rpa.report_date = wsd.order_date
WHERE rpa.report_date = CURRENT_DATE - INTERVAL '1 day'
ORDER BY rank_today
LIMIT 50;
