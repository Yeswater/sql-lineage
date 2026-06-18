-- ============================================================
-- 淘宝电商数仓测试场景 —— ETL：ODS → DWD
-- 层间转换：清洗、脱敏、退化维度、类型转换
-- 复杂度：L1~L5（直接映射、字段变换、多表JOIN、子查询）
-- ============================================================

-- ============================================================
-- ETL 1：ODS.orders + ODS.users + ODS.shops + ODS.products + ODS.categories
--       → DWD.fact_order（订单明细事实表）
-- 说明：5 表 JOIN，退化维度，状态码转中文
-- 血缘复杂度：L4（多表 JOIN）+ L2（字段变换）+ L5（LEFT JOIN）
-- ============================================================
INSERT INTO dwd.fact_order (
    order_id, user_id, user_name, shop_id, shop_name,
    prod_id, prod_name, cat_id, cat_name, brand,
    order_amt, discount_amt, pay_amt, cost_price, order_status,
    order_date, order_time, pay_time, delivery_time, confirm_time
)
SELECT
    o.order_id,
    o.user_id,
    COALESCE(u.user_name, '未知用户')         AS user_name,
    o.shop_id,
    COALESCE(s.shop_name, '未知店铺')         AS shop_name,
    o.prod_id,
    COALESCE(p.prod_name, '未知商品')         AS prod_name,
    o.cat_id,
    COALESCE(c.cat_name, '未知类目')          AS cat_name,
    COALESCE(p.brand, '其他')                 AS brand,
    o.order_amt,
    o.discount_amt,
    o.pay_amt,
    p.cost_price,
    CASE o.order_status
        WHEN 'CREATED'    THEN '已创建'
        WHEN 'PAID'       THEN '已付款'
        WHEN 'DELIVERED'  THEN '已发货'
        WHEN 'CONFIRMED'  THEN '已确认'
        WHEN 'CLOSED'     THEN '已关闭'
        WHEN 'REFUNDING'  THEN '退款中'
        ELSE '未知'
    END                                        AS order_status,
    o.order_time::DATE                         AS order_date,
    o.order_time,
    o.pay_time,
    o.delivery_time,
    o.confirm_time
FROM ods.orders o
LEFT JOIN ods.users u       ON o.user_id = u.user_id
LEFT JOIN ods.shops s       ON o.shop_id = s.shop_id
LEFT JOIN ods.products p    ON o.prod_id = p.prod_id
LEFT JOIN ods.categories c  ON o.cat_id = c.cat_id
WHERE o.is_deleted = 0;


-- ============================================================
-- ETL 2：ODS.payment → DWD.fact_payment（支付事实表）
-- 说明：直接映射，字段类型适配，空值处理
-- 血缘复杂度：L1（直接映射）+ L2（NULL处理）
-- ============================================================
INSERT INTO dwd.fact_payment (
    pay_id, order_id, user_id, shop_id,
    pay_amt, pay_type, pay_date, pay_time
)
SELECT
    pay_id,
    order_id,
    user_id,
    shop_id,
    pay_amt,
    COALESCE(pay_type, 'UNKNOWN') AS pay_type,
    pay_time::DATE                 AS pay_date,
    pay_time
FROM ods.payment
WHERE is_deleted = 0;


-- ============================================================
-- ETL 3：ODS.refund → DWD.fact_refund（退款事实表）
-- 说明：直接映射 + 状态码转枚举描述
-- 血缘复杂度：L1 + L2
-- ============================================================
INSERT INTO dwd.fact_refund (
    refund_id, order_id, user_id, shop_id,
    refund_amt, refund_reason, refund_type, refund_status,
    apply_date, apply_time, finish_time
)
SELECT
    refund_id,
    order_id,
    user_id,
    shop_id,
    refund_amt,
    COALESCE(refund_reason, '未填写原因') AS refund_reason,
    COALESCE(refund_type, 'FULL')        AS refund_type,
    CASE refund_status
        WHEN 'APPLIED'   THEN '已申请'
        WHEN 'AUDITING'  THEN '审核中'
        WHEN 'APPROVED'  THEN '已通过'
        WHEN 'REJECTED'  THEN '已驳回'
        WHEN 'FINISHED'  THEN '已完成'
        ELSE '未知'
    END                                    AS refund_status,
    apply_time::DATE                       AS apply_date,
    apply_time,
    finish_time
FROM ods.refund
WHERE is_deleted = 0;


-- ============================================================
-- ETL 4：ODS.logistics → DWD.fact_logistics（物流事实表）
-- 说明：地址脱敏（只保留省市），计算配送耗时
-- 血缘复杂度：L2（字段变换、表达式计算）+ L3（CASE WHEN）
-- ============================================================
INSERT INTO dwd.fact_logistics (
    logis_id, order_id, company_code,
    receiver_province, receiver_city, receiver_district,
    status, ship_date, sign_date, delivery_days
)
SELECT
    logis_id,
    order_id,
    COALESCE(company_code, 'OTHER')                AS company_code,
    SPLIT_PART(COALESCE(receiver_addr, ','), ',', 1) AS receiver_province,
    SPLIT_PART(COALESCE(receiver_addr, ','), ',', 2) AS receiver_city,
    SPLIT_PART(COALESCE(receiver_addr, ','), ',', 3) AS receiver_district,
    CASE status
        WHEN 'SHIPPED'     THEN '已发货'
        WHEN 'IN_TRANSIT'  THEN '运输中'
        WHEN 'DELIVERED'   THEN '已送达'
        WHEN 'SIGNED'      THEN '已签收'
        ELSE '未知'
    END                                              AS status,
    ship_time::DATE                                  AS ship_date,
    sign_time::DATE                                  AS sign_date,
    CASE
        WHEN sign_time IS NOT NULL AND ship_time IS NOT NULL
        THEN (sign_time::DATE - ship_time::DATE)
        ELSE NULL
    END                                              AS delivery_days
FROM ods.logistics
WHERE is_deleted = 0;


-- ============================================================
-- ETL 5：ODS.payment + ODS.refund + ODS.fees + ODS.settlements
--       → DWD.fact_accounting（账务流水事实表）
-- 说明：4 个来源 UNION ALL，按业务类型映射为统一账务模型
-- 血缘复杂度：L4（UNION ALL 多源合并）+ L2（字段变换）
-- ============================================================
INSERT INTO dwd.fact_accounting (
    biz_id, biz_type, order_id, shop_id, user_id,
    direction, amt, accounting_date, accounting_time, summary
)
-- 支付流水：收入
SELECT
    pay_id                     AS biz_id,
    'PAYMENT'                  AS biz_type,
    order_id,
    shop_id,
    user_id,
    'IN'                       AS direction,
    pay_amt                    AS amt,
    pay_time::DATE             AS accounting_date,
    pay_time                   AS accounting_time,
    '订单支付收入'              AS summary
FROM ods.payment
WHERE is_deleted = 0

UNION ALL

-- 退款流水：支出
SELECT
    refund_id                  AS biz_id,
    'REFUND'                   AS biz_type,
    order_id,
    shop_id,
    user_id,
    'OUT'                      AS direction,
    refund_amt                 AS amt,
    apply_time::DATE           AS accounting_date,
    apply_time                 AS accounting_time,
    '订单退款支出'              AS summary
FROM ods.refund
WHERE is_deleted = 0
  AND refund_status IN ('APPROVED', 'FINISHED')

UNION ALL

-- 费用流水：支出
SELECT
    fee_id                     AS biz_id,
    CASE fee_type
        WHEN 'COMMISSION'  THEN 'COMMISSION'
        WHEN 'PROMOTION'   THEN 'PROMOTION'
        ELSE 'OTHER_FEE'
    END                        AS biz_type,
    order_id,
    shop_id,
    NULL                       AS user_id,
    'OUT'                      AS direction,
    fee_amt                    AS amt,
    fee_time::DATE             AS accounting_date,
    fee_time                   AS accounting_time,
    CONCAT('费用[', fee_type, ']') AS summary
FROM ods.fees
WHERE is_deleted = 0
  AND fee_status = 'SETTLED'

UNION ALL

-- 结算流水：收入
SELECT
    sett_id                    AS biz_id,
    'SETTLEMENT'               AS biz_type,
    NULL                       AS order_id,
    shop_id,
    NULL                       AS user_id,
    'IN'                       AS direction,
    sett_amt                   AS amt,
    COALESCE(sett_time, CURRENT_TIMESTAMP)::DATE AS accounting_date,
    COALESCE(sett_time, CURRENT_TIMESTAMP)       AS accounting_time,
    CONCAT('结算[', period_year, '-', LPAD(period_month::TEXT, 2, '0'), ']') AS summary
FROM ods.settlements
WHERE is_deleted = 0
  AND sett_status = 'SETTLED';


-- ============================================================
-- ETL 6：ODS.users → DWD.dim_user（用户维表）
-- 说明：数据清洗、年龄分组、SCD Type 2
-- 血缘复杂度：L2（年龄计算）+ L3（CASE WHEN 分组）+ L7（CASE WHEN 多层分支）
-- ============================================================
INSERT INTO dwd.dim_user (
    user_id, user_name, gender, age_group, user_level,
    reg_date, is_active, effective_date, expiry_date
)
SELECT
    u.user_id,
    COALESCE(u.user_name, '匿名用户') AS user_name,
    COALESCE(u.gender, 'UNKNOWN')    AS gender,
    CASE
        WHEN u.birthday IS NULL THEN '未知'
        WHEN EXTRACT(YEAR FROM AGE(CURRENT_DATE, u.birthday)) < 18  THEN '18岁以下'
        WHEN EXTRACT(YEAR FROM AGE(CURRENT_DATE, u.birthday)) BETWEEN 18 AND 25 THEN '18-25岁'
        WHEN EXTRACT(YEAR FROM AGE(CURRENT_DATE, u.birthday)) BETWEEN 26 AND 35 THEN '26-35岁'
        WHEN EXTRACT(YEAR FROM AGE(CURRENT_DATE, u.birthday)) BETWEEN 36 AND 45 THEN '36-45岁'
        ELSE '45岁以上'
    END                              AS age_group,
    COALESCE(u.user_level, 'NORMAL') AS user_level,
    u.reg_time::DATE                 AS reg_date,
    1                                AS is_active,
    CURRENT_DATE                     AS effective_date,
    NULL                             AS expiry_date
FROM ods.users u
WHERE u.is_deleted = 0;


-- ============================================================
-- ETL 7：ODS.products + ODS.shops + ODS.categories
--       → DWD.dim_product（商品维表）
-- 说明：3 表 JOIN，退化店铺和父级类目
-- 血缘复杂度：L4（多表 JOIN）+ L4（子查询获取父类目名）
-- ============================================================
INSERT INTO dwd.dim_product (
    prod_id, prod_name, shop_id, shop_name,
    cat_id, cat_name, parent_cat_id, parent_cat_name,
    brand, price, cost_price, prod_status,
    effective_date, expiry_date
)
SELECT
    p.prod_id,
    p.prod_name,
    p.shop_id,
    COALESCE(s.shop_name, '未知店铺') AS shop_name,
    p.cat_id,
    COALESCE(c1.cat_name, '未知类目') AS cat_name,
    c1.parent_cat_id                  AS parent_cat_id,
    COALESCE(c2.cat_name, '')          AS parent_cat_name,
    COALESCE(p.brand, '其他')          AS brand,
    p.price,
    p.cost_price,
    COALESCE(p.prod_status, 'ONLINE')  AS prod_status,
    CURRENT_DATE                       AS effective_date,
    NULL                               AS expiry_date
FROM ods.products p
LEFT JOIN ods.shops s       ON p.shop_id = s.shop_id
LEFT JOIN ods.categories c1 ON p.cat_id = c1.cat_id
LEFT JOIN ods.categories c2 ON c1.parent_cat_id = c2.cat_id
WHERE p.is_deleted = 0;
