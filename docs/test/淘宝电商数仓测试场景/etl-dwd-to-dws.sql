-- ============================================================
-- 淘宝电商数仓测试场景 —— ETL：DWD → DWS
-- 层间转换：轻度聚合、多维度汇总
-- 复杂度：L3（聚合汇总）+ L4（多表JOIN）+ L5（CTE）+ L8（复杂表达式）
-- ============================================================

-- ============================================================
-- ETL 8：DWD.fact_order → DWS.ws_order_daily（订单日汇总）
-- 说明：按天 GROUP BY 聚合订单指标
-- 血缘复杂度：L3（聚合汇总）+ L6（窗口函数 avg）
-- ============================================================
INSERT INTO dws.ws_order_daily (
    order_date, total_order_cnt, paid_order_cnt, confirmed_cnt, closed_cnt,
    total_order_amt, total_discount_amt, total_pay_amt,
    total_user_cnt, total_shop_cnt, avg_order_amt
)
SELECT
    order_date,
    COUNT(1)                                         AS total_order_cnt,
    SUM(CASE WHEN order_status IN ('已付款','已发货','已确认') THEN 1 ELSE 0 END) AS paid_order_cnt,
    SUM(CASE WHEN order_status = '已确认' THEN 1 ELSE 0 END) AS confirmed_cnt,
    SUM(CASE WHEN order_status = '已关闭' THEN 1 ELSE 0 END) AS closed_cnt,
    COALESCE(SUM(order_amt), 0)                      AS total_order_amt,
    COALESCE(SUM(discount_amt), 0)                   AS total_discount_amt,
    COALESCE(SUM(pay_amt), 0)                        AS total_pay_amt,
    COUNT(DISTINCT user_id)                          AS total_user_cnt,
    COUNT(DISTINCT shop_id)                          AS total_shop_cnt,
    CASE
        WHEN COUNT(1) > 0
        THEN ROUND(COALESCE(SUM(pay_amt), 0) / COUNT(1), 2)
        ELSE 0
    END                                              AS avg_order_amt
FROM dwd.fact_order
GROUP BY order_date
ORDER BY order_date;


-- ============================================================
-- ETL 9：DWD.fact_order + DWD.fact_refund
--       → DWS.ws_product_daily（商品日汇总）
-- 说明：订单 LEFT JOIN 退款，按商品+天聚合
-- 血缘复杂度：L3（聚合汇总）+ L5（CTE 预聚合退款）
-- ============================================================
WITH refund_agg AS (
    SELECT
        fr.order_id,
        COUNT(1)            AS refund_cnt,
        SUM(fr.refund_amt)  AS refund_amt
    FROM dwd.fact_refund fr
    WHERE fr.refund_status IN ('已通过','已完成')
    GROUP BY fr.order_id
)
INSERT INTO dws.ws_product_daily (
    order_date, prod_id, prod_name, cat_id, cat_name,
    shop_id, shop_name,
    order_cnt, order_user_cnt, order_amt, pay_amt,
    refund_amt, refund_cnt
)
SELECT
    fo.order_date,
    fo.prod_id,
    MAX(fo.prod_name)    AS prod_name,
    MAX(fo.cat_id)       AS cat_id,
    MAX(fo.cat_name)     AS cat_name,
    fo.shop_id,
    MAX(fo.shop_name)    AS shop_name,
    COUNT(1)             AS order_cnt,
    COUNT(DISTINCT fo.user_id) AS order_user_cnt,
    COALESCE(SUM(fo.order_amt), 0)    AS order_amt,
    COALESCE(SUM(fo.pay_amt), 0)      AS pay_amt,
    COALESCE(SUM(ra.refund_amt), 0)   AS refund_amt,
    COALESCE(SUM(ra.refund_cnt), 0)   AS refund_cnt
FROM dwd.fact_order fo
LEFT JOIN refund_agg ra ON fo.order_id = ra.order_id
GROUP BY fo.order_date, fo.prod_id, fo.shop_id
ORDER BY fo.order_date, fo.prod_id;


-- ============================================================
-- ETL 10：DWD.fact_order + DWD.fact_refund + ODS.fees
--        → DWS.ws_shop_daily（店铺日汇总）
-- 说明：3 个来源 LEFT JOIN，聚合到店铺+天粒度
--        包含净收入计算（复杂表达式）
-- 血缘复杂度：L3（聚合汇总）+ L4（多表 JOIN）+ L8（净收入表达式）
-- ============================================================
INSERT INTO dws.ws_shop_daily (
    order_date, shop_id, shop_name,
    order_cnt, order_amt, pay_amt, discount_amt,
    refund_amt, refund_cnt,
    commission_fee, promotion_fee, other_fee, net_amt
)
SELECT
    fo.order_date,
    fo.shop_id,
    MAX(fo.shop_name)                         AS shop_name,
    COUNT(DISTINCT fo.order_id)               AS order_cnt,
    COALESCE(SUM(fo.order_amt), 0)            AS order_amt,
    COALESCE(SUM(fo.pay_amt), 0)              AS pay_amt,
    COALESCE(SUM(fo.discount_amt), 0)         AS discount_amt,
    COALESCE(SUM(fr.refund_amt), 0)           AS refund_amt,
    COALESCE(COUNT(DISTINCT fr.refund_id), 0) AS refund_cnt,
    COALESCE(SUM(fe_comm.fee_amt), 0)         AS commission_fee,
    COALESCE(SUM(fe_promo.fee_amt), 0)        AS promotion_fee,
    COALESCE(SUM(fe_other.fee_amt), 0)        AS other_fee,
    -- 净收入 = 实付 - 退款 - 佣金 - 推广费 - 其他费用
    COALESCE(SUM(fo.pay_amt), 0)
    - COALESCE(SUM(fr.refund_amt), 0)
    - COALESCE(SUM(fe_comm.fee_amt), 0)
    - COALESCE(SUM(fe_promo.fee_amt), 0)
    - COALESCE(SUM(fe_other.fee_amt), 0)      AS net_amt
FROM dwd.fact_order fo
LEFT JOIN (
    SELECT order_id, SUM(refund_amt) AS refund_amt, COUNT(1) AS refund_id
    FROM ods.refund WHERE is_deleted = 0 AND refund_status IN ('APPROVED','FINISHED')
    GROUP BY order_id
) fr ON fo.order_id = fr.order_id
LEFT JOIN (
    SELECT order_id, SUM(fee_amt) AS fee_amt
    FROM ods.fees WHERE is_deleted = 0 AND fee_type = 'COMMISSION' AND fee_status = 'SETTLED'
    GROUP BY order_id
) fe_comm ON fo.order_id = fe_comm.order_id
LEFT JOIN (
    SELECT order_id, SUM(fee_amt) AS fee_amt
    FROM ods.fees WHERE is_deleted = 0 AND fee_type = 'PROMOTION' AND fee_status = 'SETTLED'
    GROUP BY order_id
) fe_promo ON fo.order_id = fe_promo.order_id
LEFT JOIN (
    SELECT order_id, SUM(fee_amt) AS fee_amt
    FROM ods.fees WHERE is_deleted = 0 AND fee_type NOT IN ('COMMISSION','PROMOTION') AND fee_status = 'SETTLED'
    GROUP BY order_id
) fe_other ON fo.order_id = fe_other.order_id
GROUP BY fo.order_date, fo.shop_id
ORDER BY fo.order_date, fo.shop_id;


-- ============================================================
-- ETL 11：DWD.fact_order + DWD.dim_user
--        → DWS.ws_user_daily（用户日汇总）
-- 说明：聚合用户消费行为，关联维表获取用户属性
-- 血缘复杂度：L3（聚合）+ L4（JOIN 维表）
-- ============================================================
INSERT INTO dws.ws_user_daily (
    order_date, user_id, user_name, age_group, user_level,
    order_cnt, order_amt, pay_amt, discount_amt, refund_amt, refund_cnt
)
SELECT
    fo.order_date,
    fo.user_id,
    MAX(fo.user_name)                    AS user_name,
    COALESCE(MAX(du.age_group), '未知')  AS age_group,
    COALESCE(MAX(du.user_level), 'NORMAL') AS user_level,
    COUNT(1)                             AS order_cnt,
    COALESCE(SUM(fo.order_amt), 0)       AS order_amt,
    COALESCE(SUM(fo.pay_amt), 0)         AS pay_amt,
    COALESCE(SUM(fo.discount_amt), 0)    AS discount_amt,
    COALESCE(SUM(fr.refund_amt), 0)      AS refund_amt,
    COUNT(DISTINCT fr.refund_id)         AS refund_cnt
FROM dwd.fact_order fo
LEFT JOIN dwd.dim_user du ON fo.user_id = du.user_id
    AND du.expiry_date IS NULL
    AND du.effective_date <= fo.order_date
LEFT JOIN (
    SELECT order_id, SUM(refund_amt) AS refund_amt, 1 AS refund_id
    FROM dwd.fact_refund WHERE refund_status IN ('已通过','已完成')
    GROUP BY order_id
) fr ON fo.order_id = fr.order_id
GROUP BY fo.order_date, fo.user_id
ORDER BY fo.order_date, fo.user_id;


-- ============================================================
-- ETL 12：DWD.fact_accounting + DWD.fact_order + ODS.products
--        → DWS.ws_finance_daily（财务日汇总）
-- 说明：账务数据按店铺+天聚合，关联订单获取商品成本
-- 血缘复杂度：L3 + L4 + L8（毛利润/净利润复杂计算）
-- ============================================================
INSERT INTO dws.ws_finance_daily (
    accounting_date, shop_id, shop_name,
    total_revenue, total_refund, total_commission, total_promotion, total_other_fee,
    total_cost, gross_profit, net_profit
)
SELECT
    fa.accounting_date,
    fa.shop_id,
    COALESCE(MAX(s.shop_name), '未知店铺')    AS shop_name,
    COALESCE(SUM(CASE WHEN fa.biz_type = 'PAYMENT' THEN fa.amt ELSE 0 END), 0)     AS total_revenue,
    COALESCE(SUM(CASE WHEN fa.biz_type = 'REFUND' THEN fa.amt ELSE 0 END), 0)      AS total_refund,
    COALESCE(SUM(CASE WHEN fa.biz_type = 'COMMISSION' THEN fa.amt ELSE 0 END), 0)  AS total_commission,
    COALESCE(SUM(CASE WHEN fa.biz_type = 'PROMOTION' THEN fa.amt ELSE 0 END), 0)   AS total_promotion,
    COALESCE(SUM(CASE WHEN fa.biz_type = 'OTHER_FEE' THEN fa.amt ELSE 0 END), 0)   AS total_other_fee,
    COALESCE(SUM(fo.cost_price), 0)                                                 AS total_cost,
    -- 毛利润 = 收入 - 退款 - 商品成本
    COALESCE(SUM(CASE WHEN fa.biz_type = 'PAYMENT' THEN fa.amt ELSE 0 END), 0)
    - COALESCE(SUM(CASE WHEN fa.biz_type = 'REFUND' THEN fa.amt ELSE 0 END), 0)
    - COALESCE(SUM(fo.cost_price), 0)                                               AS gross_profit,
    -- 净利润 = 毛利润 - 佣金 - 推广费 - 其他费用
    COALESCE(SUM(CASE WHEN fa.biz_type = 'PAYMENT' THEN fa.amt ELSE 0 END), 0)
    - COALESCE(SUM(CASE WHEN fa.biz_type = 'REFUND' THEN fa.amt ELSE 0 END), 0)
    - COALESCE(SUM(fo.cost_price), 0)
    - COALESCE(SUM(CASE WHEN fa.biz_type = 'COMMISSION' THEN fa.amt ELSE 0 END), 0)
    - COALESCE(SUM(CASE WHEN fa.biz_type = 'PROMOTION' THEN fa.amt ELSE 0 END), 0)
    - COALESCE(SUM(CASE WHEN fa.biz_type = 'OTHER_FEE' THEN fa.amt ELSE 0 END), 0) AS net_profit
FROM dwd.fact_accounting fa
LEFT JOIN ods.shops s ON fa.shop_id = s.shop_id AND s.is_deleted = 0
LEFT JOIN dwd.fact_order fo ON fa.order_id = fo.order_id
WHERE fa.direction IN ('IN', 'OUT')
GROUP BY fa.accounting_date, fa.shop_id
ORDER BY fa.accounting_date, fa.shop_id;


-- ============================================================
-- ETL 13：DWS.ws_finance_daily → DWS.ws_finance_monthly（财务月汇总）
-- 说明：按月汇总财务日汇总数据
-- 血缘复杂度：L3（聚合汇总，日表→月表）
-- ============================================================
INSERT INTO dws.ws_finance_monthly (
    period_year, period_month, shop_id, shop_name,
    total_revenue, total_refund, total_commission, total_promotion, total_other_fee,
    total_cost, gross_profit, net_profit, settled_amt
)
SELECT
    EXTRACT(YEAR FROM accounting_date)::INTEGER     AS period_year,
    EXTRACT(MONTH FROM accounting_date)::INTEGER    AS period_month,
    shop_id,
    MAX(shop_name)                                   AS shop_name,
    COALESCE(SUM(total_revenue), 0)                  AS total_revenue,
    COALESCE(SUM(total_refund), 0)                   AS total_refund,
    COALESCE(SUM(total_commission), 0)               AS total_commission,
    COALESCE(SUM(total_promotion), 0)                AS total_promotion,
    COALESCE(SUM(total_other_fee), 0)                AS total_other_fee,
    COALESCE(SUM(total_cost), 0)                     AS total_cost,
    COALESCE(SUM(gross_profit), 0)                   AS gross_profit,
    COALESCE(SUM(net_profit), 0)                     AS net_profit,
    COALESCE(SUM(
        CASE WHEN accounting_date <= CURRENT_DATE
        THEN net_profit ELSE 0 END
    ), 0)                                            AS settled_amt
FROM dws.ws_finance_daily
GROUP BY EXTRACT(YEAR FROM accounting_date), EXTRACT(MONTH FROM accounting_date), shop_id
ORDER BY period_year DESC, period_month DESC, shop_id;
