-- ============================================================
-- 淘宝电商数仓测试场景 —— BI 查询：财经分析
-- 来源：ADS 应用层 + DWS 汇总层 + DWD 明细层
-- 用途：模拟 BI 财务报表查询
-- 复杂度：L3（聚合）+ L4（多表JOIN）+ L5（CTE）+ L6（窗口函数）
-- ============================================================

-- ============================================================
-- BIQ 5：利润趋势月报
-- 说明：按月查看全平台利润趋势
-- 血缘来源：DWS.ws_finance_monthly
-- 血缘复杂度：L1（SELECT 单表）+ L6（LAG 环比）
-- ============================================================
SELECT
    period_year,
    period_month,
    total_revenue,
    total_refund,
    total_cost,
    total_commission,
    total_promotion,
    gross_profit,
    gross_margin,
    net_profit,
    net_margin,
    -- 环比上月
    LAG(net_profit, 1) OVER (ORDER BY period_year, period_month) AS prev_month_net_profit,
    CASE
        WHEN LAG(net_profit, 1) OVER (ORDER BY period_year, period_month) > 0
        THEN ROUND(
            (net_profit - LAG(net_profit, 1) OVER (ORDER BY period_year, period_month))
            / LAG(net_profit, 1) OVER (ORDER BY period_year, period_month) * 100, 2
        )
        ELSE NULL
    END                                                AS profit_growth_rate
FROM dws.ws_finance_monthly
WHERE period_year >= EXTRACT(YEAR FROM CURRENT_DATE) - 1
ORDER BY period_year DESC, period_month DESC;


-- ============================================================
-- BIQ 6：店铺结算对账报表
-- 说明：店铺维度的收入/费用/结算对比分析
-- 血缘来源：DWS.ws_shop_daily + DWS.ws_finance_daily + ODS.settlements
-- 血缘复杂度：L4（多表 JOIN）+ L5（CTE 预聚合）+ L3（SUM 聚合）
-- ============================================================
WITH shop_monthly AS (
    SELECT
        wsd.shop_id,
        MAX(wsd.shop_name)                                  AS shop_name,
        EXTRACT(YEAR FROM wsd.order_date)::INTEGER          AS period_year,
        EXTRACT(MONTH FROM wsd.order_date)::INTEGER         AS period_month,
        COALESCE(SUM(wsd.pay_amt), 0)                       AS total_pay_amt,
        COALESCE(SUM(wsd.refund_amt), 0)                    AS total_refund_amt,
        COALESCE(SUM(wsd.commission_fee), 0)                AS total_commission,
        COALESCE(SUM(wsd.promotion_fee), 0)                 AS total_promotion,
        COALESCE(SUM(wsd.other_fee), 0)                     AS total_other_fee,
        COALESCE(SUM(wsd.net_amt), 0)                       AS total_net_amt
    FROM dws.ws_shop_daily wsd
    GROUP BY wsd.shop_id, EXTRACT(YEAR FROM wsd.order_date), EXTRACT(MONTH FROM wsd.order_date)
)
SELECT
    sm.period_year,
    sm.period_month,
    sm.shop_name,
    sm.total_pay_amt,
    sm.total_refund_amt,
    sm.total_commission,
    sm.total_promotion,
    sm.total_other_fee,
    sm.total_net_amt,
    COALESCE(os.sett_amt, 0)                                 AS settled_amt,
    -- 差异 = 净收入 - 已结算
    sm.total_net_amt - COALESCE(os.sett_amt, 0)              AS unsettled_amt,
    CASE
        WHEN sm.total_net_amt > 0
        THEN ROUND(COALESCE(os.sett_amt, 0) / NULLIF(sm.total_net_amt, 0), 4)
        ELSE 0
    END                                                      AS settle_ratio
FROM shop_monthly sm
LEFT JOIN ods.settlements os
    ON sm.shop_id = os.shop_id
    AND sm.period_year = os.period_year
    AND sm.period_month = os.period_month
    AND os.sett_status = 'SETTLED'
ORDER BY sm.period_year DESC, sm.period_month DESC, sm.shop_name;


-- ============================================================
-- BIQ 7：全链路经营分析（ODS → DWD → DWS → ADS → BI 完整追踪）
-- 说明：一条查询从 ADS 一路追溯到 ODS 层的完整路径
--       验证血缘分析能否追踪跨 4 层的字段来源
-- 血缘来源：ADS.rpt_profit_analysis → DWS.ws_shop_daily → DWD.fact_order
--        → ODS.orders + ODS.payment + ODS.fees
-- 血缘复杂度：L4（跨 4 层 JOIN）+ L5（子查询）+ L8（多步计算）
-- ============================================================
SELECT
    rpa.report_date,
    rpa.shop_name,
    rpa.order_cnt                                                              AS ads_order_cnt,
    rpa.total_revenue                                                          AS ads_revenue,
    rpa.net_profit                                                             AS ads_net_profit,
    -- DWS 层指标交叉验证
    wsd.pay_amt                                                                 AS dws_pay_amt,
    wsd.commission_fee                                                         AS dws_commission,
    wsd.promotion_fee                                                          AS dws_promotion,
    -- DWD 层明细
    fo.order_id                                                                AS dwd_sample_order,
    fo.pay_amt                                                                  AS dwd_pay_amt,
    fo.order_status                                                            AS dwd_order_status,
    -- ODS 层原始数据
    o.order_amt                                                                AS ods_order_amt,
    p.pay_amt                                                                   AS ods_pay_amt,
    COALESCE(f_comm.fee_total, 0)                                              AS ods_commission_fee,
    -- 数据一致性校验
    CASE
        WHEN ABS(rpa.total_revenue - COALESCE(wsd.pay_amt, 0)) < 0.01
        THEN '一致' ELSE '差异(' || ROUND(rpa.total_revenue - COALESCE(wsd.pay_amt, 0), 2)::TEXT || ')'
    END                                                                        AS ads_to_dws_check,
    CASE
        WHEN ABS(COALESCE(wsd.pay_amt, 0) - COALESCE(SUM(fo.pay_amt) OVER (PARTITION BY wsd.order_date, wsd.shop_id), 0)) < 0.01
        THEN '一致' ELSE '差异'
    END                                                                        AS dws_to_dwd_check
FROM ads.rpt_profit_analysis rpa
LEFT JOIN dws.ws_shop_daily wsd
    ON rpa.shop_id = wsd.shop_id
    AND rpa.report_date = wsd.order_date
LEFT JOIN dwd.fact_order fo
    ON wsd.shop_id = fo.shop_id
    AND wsd.order_date = fo.order_date
LEFT JOIN ods.orders o
    ON fo.order_id = o.order_id
LEFT JOIN ods.payment p
    ON fo.order_id = p.order_id
LEFT JOIN (
    SELECT order_id, SUM(fee_amt) AS fee_total
    FROM ods.fees WHERE fee_type = 'COMMISSION' AND fee_status = 'SETTLED' AND is_deleted = 0
    GROUP BY order_id
) f_comm ON fo.order_id = f_comm.order_id
WHERE rpa.report_date = CURRENT_DATE - INTERVAL '1 day'
ORDER BY rpa.net_profit DESC
LIMIT 20;
