-- ============================================================
-- 淘宝电商数仓测试场景 —— 完整建表 DDL
-- 数据库：PostgreSQL 16
-- 覆盖：ODS 11 张 + DWD 7 张 + DWS 6 张 + ADS 4 张 = 28 张表
-- ============================================================
-- 使用方式：psql -U <user> -d <db> -f schema-taobao-warehouse.sql
-- ============================================================

BEGIN;

-- ============================================================
-- 第一部分：ODS 贴源层（11 张表）
-- 直接从业务源接入，保留原始字段名和类型，仅添加批量标记
-- ============================================================

-- ODS 1：订单表
CREATE SCHEMA IF NOT EXISTS ods;

CREATE TABLE IF NOT EXISTS ods.orders (
    id                BIGSERIAL     PRIMARY KEY,
    order_id          VARCHAR(64)   NOT NULL UNIQUE,
    user_id           BIGINT        NOT NULL,
    shop_id           BIGINT        NOT NULL,
    prod_id           BIGINT        NOT NULL,
    cat_id            BIGINT,
    order_amt         NUMERIC(18,2) NOT NULL,
    discount_amt      NUMERIC(18,2) DEFAULT 0,
    pay_amt           NUMERIC(18,2) NOT NULL,
    order_status      VARCHAR(32)   NOT NULL,
    order_time        TIMESTAMP     NOT NULL,
    pay_time          TIMESTAMP,
    delivery_time     TIMESTAMP,
    confirm_time      TIMESTAMP,
    is_deleted        INTEGER       DEFAULT 0,
    batch_id          VARCHAR(64),
    etl_time          TIMESTAMP     DEFAULT CURRENT_TIMESTAMP
);

COMMENT ON TABLE ods.orders IS 'ODS 贴源层 - 订单表，从淘宝业务库同步的原始订单数据';
COMMENT ON COLUMN ods.orders.id IS '主键 ID';
COMMENT ON COLUMN ods.orders.order_id IS '订单编号（业务主键）';
COMMENT ON COLUMN ods.orders.user_id IS '买家用户 ID';
COMMENT ON COLUMN ods.orders.shop_id IS '卖家店铺 ID';
COMMENT ON COLUMN ods.orders.prod_id IS '商品 ID';
COMMENT ON COLUMN ods.orders.cat_id IS '商品类目 ID';
COMMENT ON COLUMN ods.orders.order_amt IS '订单金额（原价）';
COMMENT ON COLUMN ods.orders.discount_amt IS '优惠减免金额';
COMMENT ON COLUMN ods.orders.pay_amt IS '实付金额（订单金额-优惠）';
COMMENT ON COLUMN ods.orders.order_status IS '订单状态：CREATED=已创建, PAID=已付款, DELIVERED=已发货, CONFIRMED=已确认, CLOSED=已关闭, REFUNDING=退款中';
COMMENT ON COLUMN ods.orders.order_time IS '下单时间';
COMMENT ON COLUMN ods.orders.pay_time IS '付款时间';
COMMENT ON COLUMN ods.orders.delivery_time IS '发货时间';
COMMENT ON COLUMN ods.orders.confirm_time IS '确认收货时间';
COMMENT ON COLUMN ods.orders.is_deleted IS '逻辑删除标记：0=未删除, 1=已删除';
COMMENT ON COLUMN ods.orders.batch_id IS '批处理 ID，用于追踪数据同步批次';
COMMENT ON COLUMN ods.orders.etl_time IS 'ETL 处理时间';

CREATE INDEX IF NOT EXISTS idx_ods_orders_user ON ods.orders(user_id);
CREATE INDEX IF NOT EXISTS idx_ods_orders_shop ON ods.orders(shop_id);
CREATE INDEX IF NOT EXISTS idx_ods_orders_time ON ods.orders(order_time);
CREATE INDEX IF NOT EXISTS idx_ods_orders_status ON ods.orders(order_status);

-- ODS 2：支付流水表
CREATE TABLE IF NOT EXISTS ods.payment (
    id                BIGSERIAL     PRIMARY KEY,
    pay_id            VARCHAR(64)   NOT NULL UNIQUE,
    order_id          VARCHAR(64)   NOT NULL,
    user_id           BIGINT        NOT NULL,
    shop_id           BIGINT        NOT NULL,
    pay_amt           NUMERIC(18,2) NOT NULL,
    pay_type          VARCHAR(32),
    pay_time          TIMESTAMP     NOT NULL,
    out_trade_no      VARCHAR(128),
    is_deleted        INTEGER       DEFAULT 0,
    batch_id          VARCHAR(64),
    etl_time          TIMESTAMP     DEFAULT CURRENT_TIMESTAMP
);

COMMENT ON TABLE ods.payment IS 'ODS 贴源层 - 支付流水表，记录每笔支付的详细信息';
COMMENT ON COLUMN ods.payment.id IS '主键 ID';
COMMENT ON COLUMN ods.payment.pay_id IS '支付流水号（业务主键）';
COMMENT ON COLUMN ods.payment.order_id IS '关联的订单编号';
COMMENT ON COLUMN ods.payment.user_id IS '买家用户 ID';
COMMENT ON COLUMN ods.payment.shop_id IS '卖家店铺 ID';
COMMENT ON COLUMN ods.payment.pay_amt IS '支付金额';
COMMENT ON COLUMN ods.payment.pay_type IS '支付类型：ALIPAY=支付宝, WECHAT=微信, UNIONPAY=银联, BALANCE=余额';
COMMENT ON COLUMN ods.payment.pay_time IS '支付时间';
COMMENT ON COLUMN ods.payment.out_trade_no IS '外部交易号（第三方支付平台流水号）';
COMMENT ON COLUMN ods.payment.is_deleted IS '逻辑删除标记：0=未删除, 1=已删除';
COMMENT ON COLUMN ods.payment.batch_id IS '批处理 ID';
COMMENT ON COLUMN ods.payment.etl_time IS 'ETL 处理时间';

CREATE INDEX IF NOT EXISTS idx_ods_payment_order ON ods.payment(order_id);
CREATE INDEX IF NOT EXISTS idx_ods_payment_time ON ods.payment(pay_time);

-- ODS 3：退款表
CREATE TABLE IF NOT EXISTS ods.refund (
    id                BIGSERIAL     PRIMARY KEY,
    refund_id         VARCHAR(64)   NOT NULL UNIQUE,
    order_id          VARCHAR(64)   NOT NULL,
    user_id           BIGINT        NOT NULL,
    shop_id           BIGINT        NOT NULL,
    refund_amt        NUMERIC(18,2) NOT NULL,
    refund_reason     VARCHAR(512),
    refund_type       VARCHAR(32),
    refund_status     VARCHAR(32)   NOT NULL,
    apply_time        TIMESTAMP     NOT NULL,
    audit_time        TIMESTAMP,
    finish_time       TIMESTAMP,
    is_deleted        INTEGER       DEFAULT 0,
    batch_id          VARCHAR(64),
    etl_time          TIMESTAMP     DEFAULT CURRENT_TIMESTAMP
);

COMMENT ON TABLE ods.refund IS 'ODS 贴源层 - 退款表，记录用户提交的退款申请和处理过程';
COMMENT ON COLUMN ods.refund.id IS '主键 ID';
COMMENT ON COLUMN ods.refund.refund_id IS '退款编号（业务主键）';
COMMENT ON COLUMN ods.refund.order_id IS '关联的订单编号';
COMMENT ON COLUMN ods.refund.user_id IS '买家用户 ID';
COMMENT ON COLUMN ods.refund.shop_id IS '卖家店铺 ID';
COMMENT ON COLUMN ods.refund.refund_amt IS '退款金额';
COMMENT ON COLUMN ods.refund.refund_reason IS '退款原因';
COMMENT ON COLUMN ods.refund.refund_type IS '退款类型：FULL=全额退款, PART=部分退款';
COMMENT ON COLUMN ods.refund.refund_status IS '退款状态：APPLIED=已申请, AUDITING=审核中, APPROVED=已通过, REJECTED=已驳回, FINISHED=已完成';
COMMENT ON COLUMN ods.refund.apply_time IS '申请时间';
COMMENT ON COLUMN ods.refund.audit_time IS '审核时间';
COMMENT ON COLUMN ods.refund.finish_time IS '完成时间';
COMMENT ON COLUMN ods.refund.is_deleted IS '逻辑删除标记：0=未删除, 1=已删除';
COMMENT ON COLUMN ods.refund.batch_id IS '批处理 ID';
COMMENT ON COLUMN ods.refund.etl_time IS 'ETL 处理时间';

CREATE INDEX IF NOT EXISTS idx_ods_refund_order ON ods.refund(order_id);
CREATE INDEX IF NOT EXISTS idx_ods_refund_status ON ods.refund(refund_status);

-- ODS 4：物流表
CREATE TABLE IF NOT EXISTS ods.logistics (
    id                BIGSERIAL     PRIMARY KEY,
    logis_id          VARCHAR(64)   NOT NULL UNIQUE,
    order_id          VARCHAR(64)   NOT NULL,
    company_code      VARCHAR(64),
    tracking_no       VARCHAR(128),
    sender_name       VARCHAR(128),
    sender_phone      VARCHAR(32),
    receiver_name     VARCHAR(128),
    receiver_phone    VARCHAR(32),
    receiver_addr     VARCHAR(512),
    status            VARCHAR(32)   NOT NULL,
    ship_time         TIMESTAMP,
    sign_time         TIMESTAMP,
    is_deleted        INTEGER       DEFAULT 0,
    batch_id          VARCHAR(64),
    etl_time          TIMESTAMP     DEFAULT CURRENT_TIMESTAMP
);

COMMENT ON TABLE ods.logistics IS 'ODS 贴源层 - 物流表，记录订单的发货和物流追踪信息';
COMMENT ON COLUMN ods.logistics.id IS '主键 ID';
COMMENT ON COLUMN ods.logistics.logis_id IS '物流编号（业务主键）';
COMMENT ON COLUMN ods.logistics.order_id IS '关联的订单编号';
COMMENT ON COLUMN ods.logistics.company_code IS '物流公司编码：SF=顺丰, YT=圆通, ZTO=中通, STO=申通, YUNDA=韵达';
COMMENT ON COLUMN ods.logistics.tracking_no IS '运单号';
COMMENT ON COLUMN ods.logistics.sender_name IS '发件人姓名';
COMMENT ON COLUMN ods.logistics.sender_phone IS '发件人电话';
COMMENT ON COLUMN ods.logistics.receiver_name IS '收件人姓名';
COMMENT ON COLUMN ods.logistics.receiver_phone IS '收件人电话';
COMMENT ON COLUMN ods.logistics.receiver_addr IS '收件地址';
COMMENT ON COLUMN ods.logistics.status IS '物流状态：SHIPPED=已发货, IN_TRANSIT=运输中, DELIVERED=已送达, SIGNED=已签收';
COMMENT ON COLUMN ods.logistics.ship_time IS '发货时间';
COMMENT ON COLUMN ods.logistics.sign_time IS '签收时间';
COMMENT ON COLUMN ods.logistics.is_deleted IS '逻辑删除标记：0=未删除, 1=已删除';
COMMENT ON COLUMN ods.logistics.batch_id IS '批处理 ID';
COMMENT ON COLUMN ods.logistics.etl_time IS 'ETL 处理时间';

CREATE INDEX IF NOT EXISTS idx_ods_logistics_order ON ods.logistics(order_id);
CREATE INDEX IF NOT EXISTS idx_ods_logistics_status ON ods.logistics(status);

-- ODS 5：用户表
CREATE TABLE IF NOT EXISTS ods.users (
    id                BIGSERIAL     PRIMARY KEY,
    user_id           BIGINT        NOT NULL UNIQUE,
    user_name         VARCHAR(128),
    real_name         VARCHAR(128),
    phone             VARCHAR(32),
    email             VARCHAR(128),
    gender            VARCHAR(8),
    birthday          DATE,
    reg_time          TIMESTAMP     NOT NULL,
    user_level        VARCHAR(32)   DEFAULT 'NORMAL',
    is_deleted        INTEGER       DEFAULT 0,
    batch_id          VARCHAR(64),
    etl_time          TIMESTAMP     DEFAULT CURRENT_TIMESTAMP
);

COMMENT ON TABLE ods.users IS 'ODS 贴源层 - 用户表，淘宝平台用户基本信息';
COMMENT ON COLUMN ods.users.id IS '主键 ID';
COMMENT ON COLUMN ods.users.user_id IS '用户 ID（业务主键）';
COMMENT ON COLUMN ods.users.user_name IS '用户名（昵称）';
COMMENT ON COLUMN ods.users.real_name IS '真实姓名';
COMMENT ON COLUMN ods.users.phone IS '手机号';
COMMENT ON COLUMN ods.users.email IS '邮箱';
COMMENT ON COLUMN ods.users.gender IS '性别：MALE=男, FEMALE=女, UNKNOWN=未知';
COMMENT ON COLUMN ods.users.birthday IS '出生日期';
COMMENT ON COLUMN ods.users.reg_time IS '注册时间';
COMMENT ON COLUMN ods.users.user_level IS '用户等级：NORMAL=普通, VIP=VIP, SVIP=超级VIP';
COMMENT ON COLUMN ods.users.is_deleted IS '逻辑删除标记：0=未删除, 1=已删除';
COMMENT ON COLUMN ods.users.batch_id IS '批处理 ID';
COMMENT ON COLUMN ods.users.etl_time IS 'ETL 处理时间';

-- ODS 6：商品表
CREATE TABLE IF NOT EXISTS ods.products (
    id                BIGSERIAL     PRIMARY KEY,
    prod_id           BIGINT        NOT NULL UNIQUE,
    prod_name         VARCHAR(256)  NOT NULL,
    shop_id           BIGINT        NOT NULL,
    cat_id            BIGINT        NOT NULL,
    brand             VARCHAR(128),
    price             NUMERIC(18,2) NOT NULL,
    cost_price        NUMERIC(18,2),
    prod_status       VARCHAR(32)   DEFAULT 'ONLINE',
    shelf_time        TIMESTAMP,
    is_deleted        INTEGER       DEFAULT 0,
    batch_id          VARCHAR(64),
    etl_time          TIMESTAMP     DEFAULT CURRENT_TIMESTAMP
);

COMMENT ON TABLE ods.products IS 'ODS 贴源层 - 商品表，淘宝平台商品信息';
COMMENT ON COLUMN ods.products.id IS '主键 ID';
COMMENT ON COLUMN ods.products.prod_id IS '商品 ID（业务主键）';
COMMENT ON COLUMN ods.products.prod_name IS '商品名称';
COMMENT ON COLUMN ods.products.shop_id IS '所属店铺 ID';
COMMENT ON COLUMN ods.products.cat_id IS '所属类目 ID';
COMMENT ON COLUMN ods.products.brand IS '品牌';
COMMENT ON COLUMN ods.products.price IS '售价';
COMMENT ON COLUMN ods.products.cost_price IS '成本价';
COMMENT ON COLUMN ods.products.prod_status IS '商品状态：ONLINE=上架, OFFLINE=下架, DELETED=已删除';
COMMENT ON COLUMN ods.products.shelf_time IS '上架时间';
COMMENT ON COLUMN ods.products.is_deleted IS '逻辑删除标记：0=未删除, 1=已删除';
COMMENT ON COLUMN ods.products.batch_id IS '批处理 ID';
COMMENT ON COLUMN ods.products.etl_time IS 'ETL 处理时间';

CREATE INDEX IF NOT EXISTS idx_ods_products_shop ON ods.products(shop_id);
CREATE INDEX IF NOT EXISTS idx_ods_products_cat ON ods.products(cat_id);

-- ODS 7：店铺表
CREATE TABLE IF NOT EXISTS ods.shops (
    id                BIGSERIAL     PRIMARY KEY,
    shop_id           BIGINT        NOT NULL UNIQUE,
    shop_name         VARCHAR(256)  NOT NULL,
    user_id           BIGINT        NOT NULL,
    shop_level        VARCHAR(32)   DEFAULT 'NORMAL',
    credit_score      NUMERIC(5,2)  DEFAULT 0,
    phone             VARCHAR(32),
    address           VARCHAR(512),
    open_time         TIMESTAMP     NOT NULL,
    shop_status       VARCHAR(32)   DEFAULT 'OPEN',
    is_deleted        INTEGER       DEFAULT 0,
    batch_id          VARCHAR(64),
    etl_time          TIMESTAMP     DEFAULT CURRENT_TIMESTAMP
);

COMMENT ON TABLE ods.shops IS 'ODS 贴源层 - 店铺表，淘宝卖家店铺信息';
COMMENT ON COLUMN ods.shops.id IS '主键 ID';
COMMENT ON COLUMN ods.shops.shop_id IS '店铺 ID（业务主键）';
COMMENT ON COLUMN ods.shops.shop_name IS '店铺名称';
COMMENT ON COLUMN ods.shops.user_id IS '卖家用户 ID';
COMMENT ON COLUMN ods.shops.shop_level IS '店铺等级：NORMAL=普通, GOLD=金冠, DIAMOND=钻石, CROWN=皇冠';
COMMENT ON COLUMN ods.shops.credit_score IS '信用评分（0-100）';
COMMENT ON COLUMN ods.shops.phone IS '联系电话';
COMMENT ON COLUMN ods.shops.address IS '店铺地址';
COMMENT ON COLUMN ods.shops.open_time IS '开店时间';
COMMENT ON COLUMN ods.shops.shop_status IS '店铺状态：OPEN=营业中, CLOSED=已关闭, FROZEN=已冻结';
COMMENT ON COLUMN ods.shops.is_deleted IS '逻辑删除标记：0=未删除, 1=已删除';
COMMENT ON COLUMN ods.shops.batch_id IS '批处理 ID';
COMMENT ON COLUMN ods.shops.etl_time IS 'ETL 处理时间';

-- ODS 8：类目表
CREATE TABLE IF NOT EXISTS ods.categories (
    id                BIGSERIAL     PRIMARY KEY,
    cat_id            BIGINT        NOT NULL UNIQUE,
    cat_name          VARCHAR(256)  NOT NULL,
    parent_cat_id     BIGINT,
    cat_level         INTEGER       DEFAULT 1,
    sort_order        INTEGER       DEFAULT 0,
    is_deleted        INTEGER       DEFAULT 0,
    batch_id          VARCHAR(64),
    etl_time          TIMESTAMP     DEFAULT CURRENT_TIMESTAMP
);

COMMENT ON TABLE ods.categories IS 'ODS 贴源层 - 类目表，淘宝商品类目层级信息';
COMMENT ON COLUMN ods.categories.id IS '主键 ID';
COMMENT ON COLUMN ods.categories.cat_id IS '类目 ID（业务主键）';
COMMENT ON COLUMN ods.categories.cat_name IS '类目名称';
COMMENT ON COLUMN ods.categories.parent_cat_id IS '父级类目 ID（NULL 表示一级类目）';
COMMENT ON COLUMN ods.categories.cat_level IS '类目层级：1=一级类目, 2=二级类目, 3=三级类目';
COMMENT ON COLUMN ods.categories.sort_order IS '排序序号';
COMMENT ON COLUMN ods.categories.is_deleted IS '逻辑删除标记：0=未删除, 1=已删除';
COMMENT ON COLUMN ods.categories.batch_id IS '批处理 ID';
COMMENT ON COLUMN ods.categories.etl_time IS 'ETL 处理时间';

-- ODS 9：发票表
CREATE TABLE IF NOT EXISTS ods.invoices (
    id                BIGSERIAL     PRIMARY KEY,
    invoice_id        VARCHAR(64)   NOT NULL UNIQUE,
    order_id          VARCHAR(64)   NOT NULL,
    user_id           BIGINT        NOT NULL,
    invoice_title     VARCHAR(256),
    invoice_type      VARCHAR(32),
    invoice_amt       NUMERIC(18,2) NOT NULL,
    tax_no            VARCHAR(128),
    invoice_status    VARCHAR(32)   NOT NULL,
    invoice_time      TIMESTAMP     NOT NULL,
    is_deleted        INTEGER       DEFAULT 0,
    batch_id          VARCHAR(64),
    etl_time          TIMESTAMP     DEFAULT CURRENT_TIMESTAMP
);

COMMENT ON TABLE ods.invoices IS 'ODS 贴源层 - 发票表，订单发票申请和开具信息';
COMMENT ON COLUMN ods.invoices.id IS '主键 ID';
COMMENT ON COLUMN ods.invoices.invoice_id IS '发票编号（业务主键）';
COMMENT ON COLUMN ods.invoices.order_id IS '关联的订单编号';
COMMENT ON COLUMN ods.invoices.user_id IS '买家用户 ID';
COMMENT ON COLUMN ods.invoices.invoice_title IS '发票抬头（个人/公司名称）';
COMMENT ON COLUMN ods.invoices.invoice_type IS '发票类型：PERSONAL=个人, COMPANY=企业, VAT=增值税专用';
COMMENT ON COLUMN ods.invoices.invoice_amt IS '发票金额';
COMMENT ON COLUMN ods.invoices.tax_no IS '税号';
COMMENT ON COLUMN ods.invoices.invoice_status IS '发票状态：APPLIED=已申请, ISSUED=已开具, CANCELLED=已作废';
COMMENT ON COLUMN ods.invoices.invoice_time IS '发票开具时间';
COMMENT ON COLUMN ods.invoices.is_deleted IS '逻辑删除标记：0=未删除, 1=已删除';
COMMENT ON COLUMN ods.invoices.batch_id IS '批处理 ID';
COMMENT ON COLUMN ods.invoices.etl_time IS 'ETL 处理时间';

CREATE INDEX IF NOT EXISTS idx_ods_invoices_order ON ods.invoices(order_id);

-- ODS 10：费用表
CREATE TABLE IF NOT EXISTS ods.fees (
    id                BIGSERIAL     PRIMARY KEY,
    fee_id            VARCHAR(64)   NOT NULL UNIQUE,
    shop_id           BIGINT        NOT NULL,
    order_id          VARCHAR(64),
    fee_type          VARCHAR(64)   NOT NULL,
    fee_amt           NUMERIC(18,2) NOT NULL,
    fee_time          TIMESTAMP     NOT NULL,
    fee_status        VARCHAR(32)   NOT NULL,
    remark            VARCHAR(512),
    is_deleted        INTEGER       DEFAULT 0,
    batch_id          VARCHAR(64),
    etl_time          TIMESTAMP     DEFAULT CURRENT_TIMESTAMP
);

COMMENT ON TABLE ods.fees IS 'ODS 贴源层 - 费用表，记录店铺相关的各类费用（平台佣金、推广费、技术服务费等）';
COMMENT ON COLUMN ods.fees.id IS '主键 ID';
COMMENT ON COLUMN ods.fees.fee_id IS '费用编号（业务主键）';
COMMENT ON COLUMN ods.fees.shop_id IS '所属店铺 ID';
COMMENT ON COLUMN ods.fees.order_id IS '关联的订单编号（可为空，平台佣金等按单收取的费用关联）';
COMMENT ON COLUMN ods.fees.fee_type IS '费用类型：COMMISSION=平台佣金, PROMOTION=推广费, TECH_SVC=技术服务费, LOGISTICS=物流费, INSURANCE=保险费, PENALTY=罚金';
COMMENT ON COLUMN ods.fees.fee_amt IS '费用金额';
COMMENT ON COLUMN ods.fees.fee_time IS '费用发生时间';
COMMENT ON COLUMN ods.fees.fee_status IS '费用状态：PENDING=待结算, SETTLED=已结算, CANCELLED=已取消';
COMMENT ON COLUMN ods.fees.remark IS '备注说明';
COMMENT ON COLUMN ods.fees.is_deleted IS '逻辑删除标记：0=未删除, 1=已删除';
COMMENT ON COLUMN ods.fees.batch_id IS '批处理 ID';
COMMENT ON COLUMN ods.fees.etl_time IS 'ETL 处理时间';

CREATE INDEX IF NOT EXISTS idx_ods_fees_shop ON ods.fees(shop_id);
CREATE INDEX IF NOT EXISTS idx_ods_fees_type ON ods.fees(fee_type);

-- ODS 11：结算表
CREATE TABLE IF NOT EXISTS ods.settlements (
    id                BIGSERIAL     PRIMARY KEY,
    sett_id           VARCHAR(64)   NOT NULL UNIQUE,
    shop_id           BIGINT        NOT NULL,
    period_year       INTEGER       NOT NULL,
    period_month      INTEGER       NOT NULL,
    order_amt_total   NUMERIC(18,2) DEFAULT 0,
    fee_amt_total     NUMERIC(18,2) DEFAULT 0,
    refund_amt_total  NUMERIC(18,2) DEFAULT 0,
    sett_amt          NUMERIC(18,2) NOT NULL,
    sett_status       VARCHAR(32)   NOT NULL,
    sett_time         TIMESTAMP,
    is_deleted        INTEGER       DEFAULT 0,
    batch_id          VARCHAR(64),
    etl_time          TIMESTAMP     DEFAULT CURRENT_TIMESTAMP
);

COMMENT ON TABLE ods.settlements IS 'ODS 贴源层 - 结算表，平台周期性的店铺结算记录';
COMMENT ON COLUMN ods.settlements.id IS '主键 ID';
COMMENT ON COLUMN ods.settlements.sett_id IS '结算编号（业务主键）';
COMMENT ON COLUMN ods.settlements.shop_id IS '所属店铺 ID';
COMMENT ON COLUMN ods.settlements.period_year IS '结算周期年份';
COMMENT ON COLUMN ods.settlements.period_month IS '结算周期月份';
COMMENT ON COLUMN ods.settlements.order_amt_total IS '周期内订单总金额';
COMMENT ON COLUMN ods.settlements.fee_amt_total IS '周期内费用总金额';
COMMENT ON COLUMN ods.settlements.refund_amt_total IS '周期内退款总金额';
COMMENT ON COLUMN ods.settlements.sett_amt IS '结算金额（订单总金额-费用-退款）';
COMMENT ON COLUMN ods.settlements.sett_status IS '结算状态：PENDING=待结算, CONFIRMING=确认中, SETTLED=已结算, CANCELLED=已取消';
COMMENT ON COLUMN ods.settlements.sett_time IS '结算完成时间';
COMMENT ON COLUMN ods.settlements.is_deleted IS '逻辑删除标记：0=未删除, 1=已删除';
COMMENT ON COLUMN ods.settlements.batch_id IS '批处理 ID';
COMMENT ON COLUMN ods.settlements.etl_time IS 'ETL 处理时间';

CREATE INDEX IF NOT EXISTS idx_ods_settlements_shop ON ods.settlements(shop_id);
CREATE INDEX IF NOT EXISTS idx_ods_settlements_period ON ods.settlements(period_year, period_month);


-- ============================================================
-- 第二部分：DWD 明细层（7 张表）
-- 经过清洗、脱敏、退化维度后的明细事实表和维表
-- ============================================================

CREATE SCHEMA IF NOT EXISTS dwd;

-- DWD 1：订单明细事实表（退化店铺名、用户名、商品名到事实表）
CREATE TABLE IF NOT EXISTS dwd.fact_order (
    id                BIGSERIAL     PRIMARY KEY,
    order_id          VARCHAR(64)   NOT NULL UNIQUE,
    user_id           BIGINT        NOT NULL,
    user_name         VARCHAR(128),
    shop_id           BIGINT        NOT NULL,
    shop_name         VARCHAR(256),
    prod_id           BIGINT        NOT NULL,
    prod_name         VARCHAR(256),
    cat_id            BIGINT,
    cat_name          VARCHAR(256),
    brand             VARCHAR(128),
    order_amt         NUMERIC(18,2) NOT NULL,
    discount_amt      NUMERIC(18,2) DEFAULT 0,
    pay_amt           NUMERIC(18,2) NOT NULL,
    cost_price        NUMERIC(18,2),
    order_status      VARCHAR(32)   NOT NULL,
    order_date        DATE          NOT NULL,
    order_time        TIMESTAMP     NOT NULL,
    pay_time          TIMESTAMP,
    delivery_time     TIMESTAMP,
    confirm_time      TIMESTAMP,
    etl_time          TIMESTAMP     DEFAULT CURRENT_TIMESTAMP
);

COMMENT ON TABLE dwd.fact_order IS 'DWD 明细层 - 订单明细事实表，退化维度的宽表';
COMMENT ON COLUMN dwd.fact_order.id IS '主键 ID';
COMMENT ON COLUMN dwd.fact_order.order_id IS '订单编号';
COMMENT ON COLUMN dwd.fact_order.user_id IS '买家用户 ID';
COMMENT ON COLUMN dwd.fact_order.user_name IS '买家用户名（退化维度）';
COMMENT ON COLUMN dwd.fact_order.shop_id IS '卖家店铺 ID';
COMMENT ON COLUMN dwd.fact_order.shop_name IS '店铺名称（退化维度）';
COMMENT ON COLUMN dwd.fact_order.prod_id IS '商品 ID';
COMMENT ON COLUMN dwd.fact_order.prod_name IS '商品名称（退化维度）';
COMMENT ON COLUMN dwd.fact_order.cat_id IS '类目 ID';
COMMENT ON COLUMN dwd.fact_order.cat_name IS '类目名称（退化维度）';
COMMENT ON COLUMN dwd.fact_order.brand IS '品牌（退化维度）';
COMMENT ON COLUMN dwd.fact_order.order_amt IS '订单金额';
COMMENT ON COLUMN dwd.fact_order.discount_amt IS '优惠金额';
COMMENT ON COLUMN dwd.fact_order.pay_amt IS '实付金额';
COMMENT ON COLUMN dwd.fact_order.cost_price IS '商品成本价（退化维度）';
COMMENT ON COLUMN dwd.fact_order.order_status IS '订单状态';
COMMENT ON COLUMN dwd.fact_order.order_date IS '下单日期（分区键）';
COMMENT ON COLUMN dwd.fact_order.order_time IS '下单时间';
COMMENT ON COLUMN dwd.fact_order.pay_time IS '付款时间';
COMMENT ON COLUMN dwd.fact_order.delivery_time IS '发货时间';
COMMENT ON COLUMN dwd.fact_order.confirm_time IS '确认收货时间';
COMMENT ON COLUMN dwd.fact_order.etl_time IS 'ETL 处理时间';

CREATE INDEX IF NOT EXISTS idx_dwd_fact_order_date ON dwd.fact_order(order_date);
CREATE INDEX IF NOT EXISTS idx_dwd_fact_order_user ON dwd.fact_order(user_id);
CREATE INDEX IF NOT EXISTS idx_dwd_fact_order_shop ON dwd.fact_order(shop_id);
CREATE INDEX IF NOT EXISTS idx_dwd_fact_order_status ON dwd.fact_order(order_status);

-- DWD 2：支付事实表
CREATE TABLE IF NOT EXISTS dwd.fact_payment (
    id                BIGSERIAL     PRIMARY KEY,
    pay_id            VARCHAR(64)   NOT NULL UNIQUE,
    order_id          VARCHAR(64)   NOT NULL,
    user_id           BIGINT        NOT NULL,
    shop_id           BIGINT        NOT NULL,
    pay_amt           NUMERIC(18,2) NOT NULL,
    pay_type          VARCHAR(32),
    pay_date          DATE          NOT NULL,
    pay_time          TIMESTAMP     NOT NULL,
    etl_time          TIMESTAMP     DEFAULT CURRENT_TIMESTAMP
);

COMMENT ON TABLE dwd.fact_payment IS 'DWD 明细层 - 支付事实表';
COMMENT ON COLUMN dwd.fact_payment.id IS '主键 ID';
COMMENT ON COLUMN dwd.fact_payment.pay_id IS '支付流水号';
COMMENT ON COLUMN dwd.fact_payment.order_id IS '关联订单编号';
COMMENT ON COLUMN dwd.fact_payment.user_id IS '买家用户 ID';
COMMENT ON COLUMN dwd.fact_payment.shop_id IS '卖家店铺 ID';
COMMENT ON COLUMN dwd.fact_payment.pay_amt IS '支付金额';
COMMENT ON COLUMN dwd.fact_payment.pay_type IS '支付类型';
COMMENT ON COLUMN dwd.fact_payment.pay_date IS '支付日期（分区键）';
COMMENT ON COLUMN dwd.fact_payment.pay_time IS '支付时间';
COMMENT ON COLUMN dwd.fact_payment.etl_time IS 'ETL 处理时间';

CREATE INDEX IF NOT EXISTS idx_dwd_fact_payment_order ON dwd.fact_payment(order_id);
CREATE INDEX IF NOT EXISTS idx_dwd_fact_payment_date ON dwd.fact_payment(pay_date);

-- DWD 3：退款事实表
CREATE TABLE IF NOT EXISTS dwd.fact_refund (
    id                BIGSERIAL     PRIMARY KEY,
    refund_id         VARCHAR(64)   NOT NULL UNIQUE,
    order_id          VARCHAR(64)   NOT NULL,
    user_id           BIGINT        NOT NULL,
    shop_id           BIGINT        NOT NULL,
    refund_amt        NUMERIC(18,2) NOT NULL,
    refund_reason     VARCHAR(512),
    refund_type       VARCHAR(32),
    refund_status     VARCHAR(32)   NOT NULL,
    apply_date        DATE          NOT NULL,
    apply_time        TIMESTAMP     NOT NULL,
    finish_time       TIMESTAMP,
    etl_time          TIMESTAMP     DEFAULT CURRENT_TIMESTAMP
);

COMMENT ON TABLE dwd.fact_refund IS 'DWD 明细层 - 退款事实表';
COMMENT ON COLUMN dwd.fact_refund.id IS '主键 ID';
COMMENT ON COLUMN dwd.fact_refund.refund_id IS '退款编号';
COMMENT ON COLUMN dwd.fact_refund.order_id IS '关联订单编号';
COMMENT ON COLUMN dwd.fact_refund.user_id IS '买家用户 ID';
COMMENT ON COLUMN dwd.fact_refund.shop_id IS '卖家店铺 ID';
COMMENT ON COLUMN dwd.fact_refund.refund_amt IS '退款金额';
COMMENT ON COLUMN dwd.fact_refund.refund_reason IS '退款原因';
COMMENT ON COLUMN dwd.fact_refund.refund_type IS '退款类型';
COMMENT ON COLUMN dwd.fact_refund.refund_status IS '退款状态';
COMMENT ON COLUMN dwd.fact_refund.apply_date IS '申请日期（分区键）';
COMMENT ON COLUMN dwd.fact_refund.apply_time IS '申请时间';
COMMENT ON COLUMN dwd.fact_refund.finish_time IS '完成时间';
COMMENT ON COLUMN dwd.fact_refund.etl_time IS 'ETL 处理时间';

CREATE INDEX IF NOT EXISTS idx_dwd_fact_refund_order ON dwd.fact_refund(order_id);
CREATE INDEX IF NOT EXISTS idx_dwd_fact_refund_date ON dwd.fact_refund(apply_date);

-- DWD 4：物流事实表
CREATE TABLE IF NOT EXISTS dwd.fact_logistics (
    id                BIGSERIAL     PRIMARY KEY,
    logis_id          VARCHAR(64)   NOT NULL UNIQUE,
    order_id          VARCHAR(64)   NOT NULL,
    company_code      VARCHAR(64),
    receiver_province VARCHAR(64),
    receiver_city     VARCHAR(64),
    receiver_district VARCHAR(64),
    status            VARCHAR(32)   NOT NULL,
    ship_date         DATE,
    sign_date         DATE,
    delivery_days     INTEGER,
    etl_time          TIMESTAMP     DEFAULT CURRENT_TIMESTAMP
);

COMMENT ON TABLE dwd.fact_logistics IS 'DWD 明细层 - 物流事实表';
COMMENT ON COLUMN dwd.fact_logistics.id IS '主键 ID';
COMMENT ON COLUMN dwd.fact_logistics.logis_id IS '物流编号';
COMMENT ON COLUMN dwd.fact_logistics.order_id IS '关联订单编号';
COMMENT ON COLUMN dwd.fact_logistics.company_code IS '物流公司编码';
COMMENT ON COLUMN dwd.fact_logistics.receiver_province IS '收件省份（脱敏，只保留省）';
COMMENT ON COLUMN dwd.fact_logistics.receiver_city IS '收件城市';
COMMENT ON COLUMN dwd.fact_logistics.receiver_district IS '收件区县';
COMMENT ON COLUMN dwd.fact_logistics.status IS '物流状态';
COMMENT ON COLUMN dwd.fact_logistics.ship_date IS '发货日期';
COMMENT ON COLUMN dwd.fact_logistics.sign_date IS '签收日期';
COMMENT ON COLUMN dwd.fact_logistics.delivery_days IS '配送耗时（签收日期-发货日期，天）';
COMMENT ON COLUMN dwd.fact_logistics.etl_time IS 'ETL 处理时间';

CREATE INDEX IF NOT EXISTS idx_dwd_fact_logistics_order ON dwd.fact_logistics(order_id);

-- DWD 5：账务流水事实表（交易域+财经域的桥接表）
CREATE TABLE IF NOT EXISTS dwd.fact_accounting (
    id                BIGSERIAL     PRIMARY KEY,
    biz_id            VARCHAR(64)   NOT NULL,
    biz_type          VARCHAR(32)   NOT NULL,
    order_id          VARCHAR(64),
    shop_id           BIGINT        NOT NULL,
    user_id           BIGINT,
    direction         VARCHAR(8)    NOT NULL,
    amt               NUMERIC(18,2) NOT NULL,
    accounting_date   DATE          NOT NULL,
    accounting_time   TIMESTAMP     NOT NULL,
    summary           VARCHAR(256),
    etl_time          TIMESTAMP     DEFAULT CURRENT_TIMESTAMP
);

COMMENT ON TABLE dwd.fact_accounting IS 'DWD 明细层 - 账务流水事实表，交易域和财经域的桥接，记录每条资金变动（收入/支出）';
COMMENT ON COLUMN dwd.fact_accounting.id IS '主键 ID';
COMMENT ON COLUMN dwd.fact_accounting.biz_id IS '业务编号（对应支付ID/退款ID/费用ID）';
COMMENT ON COLUMN dwd.fact_accounting.biz_type IS '业务类型：PAYMENT=支付, REFUND=退款, COMMISSION=佣金, PROMOTION=推广费, SETTLEMENT=结算';
COMMENT ON COLUMN dwd.fact_accounting.order_id IS '关联订单编号';
COMMENT ON COLUMN dwd.fact_accounting.shop_id IS '所属店铺 ID';
COMMENT ON COLUMN dwd.fact_accounting.user_id IS '用户 ID';
COMMENT ON COLUMN dwd.fact_accounting.direction IS '资金方向：IN=收入, OUT=支出';
COMMENT ON COLUMN dwd.fact_accounting.amt IS '金额';
COMMENT ON COLUMN dwd.fact_accounting.accounting_date IS '记账日期（分区键）';
COMMENT ON COLUMN dwd.fact_accounting.accounting_time IS '记账时间';
COMMENT ON COLUMN dwd.fact_accounting.summary IS '摘要说明';
COMMENT ON COLUMN dwd.fact_accounting.etl_time IS 'ETL 处理时间';

CREATE INDEX IF NOT EXISTS idx_dwd_fact_accounting_shop ON dwd.fact_accounting(shop_id);
CREATE INDEX IF NOT EXISTS idx_dwd_fact_accounting_date ON dwd.fact_accounting(accounting_date);
CREATE INDEX IF NOT EXISTS idx_dwd_fact_accounting_type ON dwd.fact_accounting(biz_type);

-- DWD 6：用户维表（SCD 缓慢变化维 Type 2）
CREATE TABLE IF NOT EXISTS dwd.dim_user (
    id                BIGSERIAL     PRIMARY KEY,
    user_id           BIGINT        NOT NULL,
    user_name         VARCHAR(128),
    gender            VARCHAR(8),
    age_group         VARCHAR(32),
    user_level        VARCHAR(32),
    reg_date          DATE,
    is_active         INTEGER       DEFAULT 1,
    effective_date    DATE          NOT NULL,
    expiry_date       DATE,
    etl_time          TIMESTAMP     DEFAULT CURRENT_TIMESTAMP
);

COMMENT ON TABLE dwd.dim_user IS 'DWD 明细层 - 用户维表（SCD Type 2，支持缓慢变化维）';
COMMENT ON COLUMN dwd.dim_user.id IS '主键 ID';
COMMENT ON COLUMN dwd.dim_user.user_id IS '用户 ID（业务主键）';
COMMENT ON COLUMN dwd.dim_user.user_name IS '用户名';
COMMENT ON COLUMN dwd.dim_user.gender IS '性别';
COMMENT ON COLUMN dwd.dim_user.age_group IS '年龄段：UNDER_18=18以下, AGE_18_25=18-25, AGE_26_35=26-35, AGE_36_45=36-45, ABOVE_45=45以上';
COMMENT ON COLUMN dwd.dim_user.user_level IS '用户等级';
COMMENT ON COLUMN dwd.dim_user.reg_date IS '注册日期';
COMMENT ON COLUMN dwd.dim_user.is_active IS '是否活跃：1=活跃, 0=非活跃';
COMMENT ON COLUMN dwd.dim_user.effective_date IS '生效日期（SCD Type 2 起始日期）';
COMMENT ON COLUMN dwd.dim_user.expiry_date IS '失效日期（SCD Type 2 结束日期，NULL 表示当前有效）';
COMMENT ON COLUMN dwd.dim_user.etl_time IS 'ETL 处理时间';

CREATE INDEX IF NOT EXISTS idx_dwd_dim_user_id ON dwd.dim_user(user_id);

-- DWD 7：商品维表
CREATE TABLE IF NOT EXISTS dwd.dim_product (
    id                BIGSERIAL     PRIMARY KEY,
    prod_id           BIGINT        NOT NULL,
    prod_name         VARCHAR(256)  NOT NULL,
    shop_id           BIGINT        NOT NULL,
    shop_name         VARCHAR(256),
    cat_id            BIGINT        NOT NULL,
    cat_name          VARCHAR(256),
    parent_cat_id     BIGINT,
    parent_cat_name   VARCHAR(256),
    brand             VARCHAR(128),
    price             NUMERIC(18,2) NOT NULL,
    cost_price        NUMERIC(18,2),
    prod_status       VARCHAR(32),
    effective_date    DATE          NOT NULL,
    expiry_date       DATE,
    etl_time          TIMESTAMP     DEFAULT CURRENT_TIMESTAMP
);

COMMENT ON TABLE dwd.dim_product IS 'DWD 明细层 - 商品维表（SCD Type 2，退化店铺和类目信息）';
COMMENT ON COLUMN dwd.dim_product.id IS '主键 ID';
COMMENT ON COLUMN dwd.dim_product.prod_id IS '商品 ID';
COMMENT ON COLUMN dwd.dim_product.prod_name IS '商品名称';
COMMENT ON COLUMN dwd.dim_product.shop_id IS '所属店铺 ID';
COMMENT ON COLUMN dwd.dim_product.shop_name IS '店铺名称（退化维度）';
COMMENT ON COLUMN dwd.dim_product.cat_id IS '所属类目 ID';
COMMENT ON COLUMN dwd.dim_product.cat_name IS '类目名称（退化维度）';
COMMENT ON COLUMN dwd.dim_product.parent_cat_id IS '父级类目 ID';
COMMENT ON COLUMN dwd.dim_product.parent_cat_name IS '父级类目名称（退化维度）';
COMMENT ON COLUMN dwd.dim_product.brand IS '品牌';
COMMENT ON COLUMN dwd.dim_product.price IS '售价';
COMMENT ON COLUMN dwd.dim_product.cost_price IS '成本价';
COMMENT ON COLUMN dwd.dim_product.prod_status IS '商品状态';
COMMENT ON COLUMN dwd.dim_product.effective_date IS '生效日期';
COMMENT ON COLUMN dwd.dim_product.expiry_date IS '失效日期（NULL 表示当前有效）';
COMMENT ON COLUMN dwd.dim_product.etl_time IS 'ETL 处理时间';

CREATE INDEX IF NOT EXISTS idx_dwd_dim_product_id ON dwd.dim_product(prod_id);
CREATE INDEX IF NOT EXISTS idx_dwd_dim_product_cat ON dwd.dim_product(cat_id);


-- ============================================================
-- 第三部分：DWS 汇总层（6 张表）
-- 按业务主题轻度聚合，天/月粒度
-- ============================================================

CREATE SCHEMA IF NOT EXISTS dws;

-- DWS 1：订单日汇总表
CREATE TABLE IF NOT EXISTS dws.ws_order_daily (
    id                BIGSERIAL     PRIMARY KEY,
    order_date        DATE          NOT NULL,
    total_order_cnt   INTEGER       NOT NULL DEFAULT 0,
    paid_order_cnt    INTEGER       NOT NULL DEFAULT 0,
    confirmed_cnt     INTEGER       NOT NULL DEFAULT 0,
    closed_cnt        INTEGER       NOT NULL DEFAULT 0,
    total_order_amt   NUMERIC(18,2) NOT NULL DEFAULT 0,
    total_discount_amt NUMERIC(18,2) NOT NULL DEFAULT 0,
    total_pay_amt     NUMERIC(18,2) NOT NULL DEFAULT 0,
    total_user_cnt    INTEGER       NOT NULL DEFAULT 0,
    total_shop_cnt    INTEGER       NOT NULL DEFAULT 0,
    avg_order_amt     NUMERIC(18,2),
    etl_time          TIMESTAMP     DEFAULT CURRENT_TIMESTAMP,
    UNIQUE(order_date)
);

COMMENT ON TABLE dws.ws_order_daily IS 'DWS 汇总层 - 订单日汇总表，按天聚合订单指标';
COMMENT ON COLUMN dws.ws_order_daily.id IS '主键 ID';
COMMENT ON COLUMN dws.ws_order_daily.order_date IS '订单日期';
COMMENT ON COLUMN dws.ws_order_daily.total_order_cnt IS '总订单数';
COMMENT ON COLUMN dws.ws_order_daily.paid_order_cnt IS '已付款订单数';
COMMENT ON COLUMN dws.ws_order_daily.confirmed_cnt IS '已确认收货订单数';
COMMENT ON COLUMN dws.ws_order_daily.closed_cnt IS '已关闭订单数';
COMMENT ON COLUMN dws.ws_order_daily.total_order_amt IS '总订单金额';
COMMENT ON COLUMN dws.ws_order_daily.total_discount_amt IS '总优惠金额';
COMMENT ON COLUMN dws.ws_order_daily.total_pay_amt IS '总实付金额';
COMMENT ON COLUMN dws.ws_order_daily.total_user_cnt IS '总下单用户数（去重）';
COMMENT ON COLUMN dws.ws_order_daily.total_shop_cnt IS '总涉及店铺数（去重）';
COMMENT ON COLUMN dws.ws_order_daily.avg_order_amt IS '平均订单金额（总实付/总订单数）';
COMMENT ON COLUMN dws.ws_order_daily.etl_time IS 'ETL 处理时间';

CREATE INDEX IF NOT EXISTS idx_dws_order_daily_date ON dws.ws_order_daily(order_date);

-- DWS 2：商品日汇总表
CREATE TABLE IF NOT EXISTS dws.ws_product_daily (
    id                BIGSERIAL     PRIMARY KEY,
    order_date        DATE          NOT NULL,
    prod_id           BIGINT        NOT NULL,
    prod_name         VARCHAR(256),
    cat_id            BIGINT,
    cat_name          VARCHAR(256),
    shop_id           BIGINT        NOT NULL,
    shop_name         VARCHAR(256),
    order_cnt         INTEGER       NOT NULL DEFAULT 0,
    order_user_cnt    INTEGER       NOT NULL DEFAULT 0,
    order_amt         NUMERIC(18,2) NOT NULL DEFAULT 0,
    pay_amt           NUMERIC(18,2) NOT NULL DEFAULT 0,
    refund_amt        NUMERIC(18,2) DEFAULT 0,
    refund_cnt        INTEGER       DEFAULT 0,
    etl_time          TIMESTAMP     DEFAULT CURRENT_TIMESTAMP,
    UNIQUE(order_date, prod_id)
);

COMMENT ON TABLE dws.ws_product_daily IS 'DWS 汇总层 - 商品日汇总表，按商品维度聚合日指标';
COMMENT ON COLUMN dws.ws_product_daily.id IS '主键 ID';
COMMENT ON COLUMN dws.ws_product_daily.order_date IS '订单日期';
COMMENT ON COLUMN dws.ws_product_daily.prod_id IS '商品 ID';
COMMENT ON COLUMN dws.ws_product_daily.prod_name IS '商品名称';
COMMENT ON COLUMN dws.ws_product_daily.cat_id IS '类目 ID';
COMMENT ON COLUMN dws.ws_product_daily.cat_name IS '类目名称';
COMMENT ON COLUMN dws.ws_product_daily.shop_id IS '店铺 ID';
COMMENT ON COLUMN dws.ws_product_daily.shop_name IS '店铺名称';
COMMENT ON COLUMN dws.ws_product_daily.order_cnt IS '订单数';
COMMENT ON COLUMN dws.ws_product_daily.order_user_cnt IS '下单用户数（去重）';
COMMENT ON COLUMN dws.ws_product_daily.order_amt IS '订单金额';
COMMENT ON COLUMN dws.ws_product_daily.pay_amt IS '实付金额';
COMMENT ON COLUMN dws.ws_product_daily.refund_amt IS '退款金额';
COMMENT ON COLUMN dws.ws_product_daily.refund_cnt IS '退款订单数';
COMMENT ON COLUMN dws.ws_product_daily.etl_time IS 'ETL 处理时间';

CREATE INDEX IF NOT EXISTS idx_dws_product_daily_date ON dws.ws_product_daily(order_date);
CREATE INDEX IF NOT EXISTS idx_dws_product_daily_prod ON dws.ws_product_daily(prod_id);
CREATE INDEX IF NOT EXISTS idx_dws_product_daily_cat ON dws.ws_product_daily(cat_id);

-- DWS 3：店铺日汇总表
CREATE TABLE IF NOT EXISTS dws.ws_shop_daily (
    id                BIGSERIAL     PRIMARY KEY,
    order_date        DATE          NOT NULL,
    shop_id           BIGINT        NOT NULL,
    shop_name         VARCHAR(256),
    order_cnt         INTEGER       NOT NULL DEFAULT 0,
    order_amt         NUMERIC(18,2) NOT NULL DEFAULT 0,
    pay_amt           NUMERIC(18,2) NOT NULL DEFAULT 0,
    discount_amt      NUMERIC(18,2) DEFAULT 0,
    refund_amt        NUMERIC(18,2) DEFAULT 0,
    refund_cnt        INTEGER       DEFAULT 0,
    commission_fee    NUMERIC(18,2) DEFAULT 0,
    promotion_fee     NUMERIC(18,2) DEFAULT 0,
    other_fee         NUMERIC(18,2) DEFAULT 0,
    net_amt           NUMERIC(18,2) DEFAULT 0,
    etl_time          TIMESTAMP     DEFAULT CURRENT_TIMESTAMP,
    UNIQUE(order_date, shop_id)
);

COMMENT ON TABLE dws.ws_shop_daily IS 'DWS 汇总层 - 店铺日汇总表，含收入/费用/净收入';
COMMENT ON COLUMN dws.ws_shop_daily.id IS '主键 ID';
COMMENT ON COLUMN dws.ws_shop_daily.order_date IS '订单日期';
COMMENT ON COLUMN dws.ws_shop_daily.shop_id IS '店铺 ID';
COMMENT ON COLUMN dws.ws_shop_daily.shop_name IS '店铺名称';
COMMENT ON COLUMN dws.ws_shop_daily.order_cnt IS '订单数';
COMMENT ON COLUMN dws.ws_shop_daily.order_amt IS '订单金额';
COMMENT ON COLUMN dws.ws_shop_daily.pay_amt IS '实付金额';
COMMENT ON COLUMN dws.ws_shop_daily.discount_amt IS '优惠金额';
COMMENT ON COLUMN dws.ws_shop_daily.refund_amt IS '退款金额';
COMMENT ON COLUMN dws.ws_shop_daily.refund_cnt IS '退款订单数';
COMMENT ON COLUMN dws.ws_shop_daily.commission_fee IS '平台佣金';
COMMENT ON COLUMN dws.ws_shop_daily.promotion_fee IS '推广费';
COMMENT ON COLUMN dws.ws_shop_daily.other_fee IS '其他费用';
COMMENT ON COLUMN dws.ws_shop_daily.net_amt IS '净收入（实付-退款-佣金-推广-其他）';
COMMENT ON COLUMN dws.ws_shop_daily.etl_time IS 'ETL 处理时间';

CREATE INDEX IF NOT EXISTS idx_dws_shop_daily_date ON dws.ws_shop_daily(order_date);
CREATE INDEX IF NOT EXISTS idx_dws_shop_daily_shop ON dws.ws_shop_daily(shop_id);

-- DWS 4：用户日汇总表
CREATE TABLE IF NOT EXISTS dws.ws_user_daily (
    id                BIGSERIAL     PRIMARY KEY,
    order_date        DATE          NOT NULL,
    user_id           BIGINT        NOT NULL,
    user_name         VARCHAR(128),
    age_group         VARCHAR(32),
    user_level        VARCHAR(32),
    order_cnt         INTEGER       NOT NULL DEFAULT 0,
    order_amt         NUMERIC(18,2) NOT NULL DEFAULT 0,
    pay_amt           NUMERIC(18,2) NOT NULL DEFAULT 0,
    discount_amt      NUMERIC(18,2) DEFAULT 0,
    refund_amt        NUMERIC(18,2) DEFAULT 0,
    refund_cnt        INTEGER       DEFAULT 0,
    etl_time          TIMESTAMP     DEFAULT CURRENT_TIMESTAMP,
    UNIQUE(order_date, user_id)
);

COMMENT ON TABLE dws.ws_user_daily IS 'DWS 汇总层 - 用户日汇总表，按用户维度聚合消费行为';
COMMENT ON COLUMN dws.ws_user_daily.id IS '主键 ID';
COMMENT ON COLUMN dws.ws_user_daily.order_date IS '订单日期';
COMMENT ON COLUMN dws.ws_user_daily.user_id IS '用户 ID';
COMMENT ON COLUMN dws.ws_user_daily.user_name IS '用户名';
COMMENT ON COLUMN dws.ws_user_daily.age_group IS '年龄段';
COMMENT ON COLUMN dws.ws_user_daily.user_level IS '用户等级';
COMMENT ON COLUMN dws.ws_user_daily.order_cnt IS '订单数';
COMMENT ON COLUMN dws.ws_user_daily.order_amt IS '订单金额';
COMMENT ON COLUMN dws.ws_user_daily.pay_amt IS '实付金额';
COMMENT ON COLUMN dws.ws_user_daily.discount_amt IS '优惠金额';
COMMENT ON COLUMN dws.ws_user_daily.refund_amt IS '退款金额';
COMMENT ON COLUMN dws.ws_user_daily.refund_cnt IS '退款订单数';
COMMENT ON COLUMN dws.ws_user_daily.etl_time IS 'ETL 处理时间';

CREATE INDEX IF NOT EXISTS idx_dws_user_daily_date ON dws.ws_user_daily(order_date);
CREATE INDEX IF NOT EXISTS idx_dws_user_daily_user ON dws.ws_user_daily(user_id);

-- DWS 5：财务日汇总表
CREATE TABLE IF NOT EXISTS dws.ws_finance_daily (
    id                BIGSERIAL     PRIMARY KEY,
    accounting_date   DATE          NOT NULL,
    shop_id           BIGINT        NOT NULL,
    shop_name         VARCHAR(256),
    total_revenue     NUMERIC(18,2) NOT NULL DEFAULT 0,
    total_refund      NUMERIC(18,2) NOT NULL DEFAULT 0,
    total_commission  NUMERIC(18,2) NOT NULL DEFAULT 0,
    total_promotion   NUMERIC(18,2) NOT NULL DEFAULT 0,
    total_other_fee   NUMERIC(18,2) NOT NULL DEFAULT 0,
    total_cost        NUMERIC(18,2) NOT NULL DEFAULT 0,
    gross_profit      NUMERIC(18,2) NOT NULL DEFAULT 0,
    net_profit        NUMERIC(18,2) NOT NULL DEFAULT 0,
    etl_time          TIMESTAMP     DEFAULT CURRENT_TIMESTAMP,
    UNIQUE(accounting_date, shop_id)
);

COMMENT ON TABLE dws.ws_finance_daily IS 'DWS 汇总层 - 财务日汇总表，按日、店铺汇总财务指标';
COMMENT ON COLUMN dws.ws_finance_daily.id IS '主键 ID';
COMMENT ON COLUMN dws.ws_finance_daily.accounting_date IS '记账日期';
COMMENT ON COLUMN dws.ws_finance_daily.shop_id IS '店铺 ID';
COMMENT ON COLUMN dws.ws_finance_daily.shop_name IS '店铺名称';
COMMENT ON COLUMN dws.ws_finance_daily.total_revenue IS '总收入（实付金额-退款）';
COMMENT ON COLUMN dws.ws_finance_daily.total_refund IS '总退款';
COMMENT ON COLUMN dws.ws_finance_daily.total_commission IS '总佣金';
COMMENT ON COLUMN dws.ws_finance_daily.total_promotion IS '总推广费';
COMMENT ON COLUMN dws.ws_finance_daily.total_other_fee IS '其他费用';
COMMENT ON COLUMN dws.ws_finance_daily.total_cost IS '总成本（商品成本）';
COMMENT ON COLUMN dws.ws_finance_daily.gross_profit IS '毛利润（总收入-总成本）';
COMMENT ON COLUMN dws.ws_finance_daily.net_profit IS '净利润（毛利润-佣金-推广-其他）';
COMMENT ON COLUMN dws.ws_finance_daily.etl_time IS 'ETL 处理时间';

CREATE INDEX IF NOT EXISTS idx_dws_finance_daily_date ON dws.ws_finance_daily(accounting_date);
CREATE INDEX IF NOT EXISTS idx_dws_finance_daily_shop ON dws.ws_finance_daily(shop_id);

-- DWS 6：财务月汇总表
CREATE TABLE IF NOT EXISTS dws.ws_finance_monthly (
    id                BIGSERIAL     PRIMARY KEY,
    period_year       INTEGER       NOT NULL,
    period_month      INTEGER       NOT NULL,
    shop_id           BIGINT        NOT NULL,
    shop_name         VARCHAR(256),
    total_revenue     NUMERIC(18,2) NOT NULL DEFAULT 0,
    total_refund      NUMERIC(18,2) NOT NULL DEFAULT 0,
    total_commission  NUMERIC(18,2) NOT NULL DEFAULT 0,
    total_promotion   NUMERIC(18,2) NOT NULL DEFAULT 0,
    total_other_fee   NUMERIC(18,2) NOT NULL DEFAULT 0,
    total_cost        NUMERIC(18,2) NOT NULL DEFAULT 0,
    gross_profit      NUMERIC(18,2) NOT NULL DEFAULT 0,
    net_profit        NUMERIC(18,2) NOT NULL DEFAULT 0,
    settled_amt       NUMERIC(18,2) DEFAULT 0,
    etl_time          TIMESTAMP     DEFAULT CURRENT_TIMESTAMP,
    UNIQUE(period_year, period_month, shop_id)
);

COMMENT ON TABLE dws.ws_finance_monthly IS 'DWS 汇总层 - 财务月汇总表，按月聚合财务指标';
COMMENT ON COLUMN dws.ws_finance_monthly.id IS '主键 ID';
COMMENT ON COLUMN dws.ws_finance_monthly.period_year IS '年份';
COMMENT ON COLUMN dws.ws_finance_monthly.period_month IS '月份';
COMMENT ON COLUMN dws.ws_finance_monthly.shop_id IS '店铺 ID';
COMMENT ON COLUMN dws.ws_finance_monthly.shop_name IS '店铺名称';
COMMENT ON COLUMN dws.ws_finance_monthly.total_revenue IS '总收入';
COMMENT ON COLUMN dws.ws_finance_monthly.total_refund IS '总退款';
COMMENT ON COLUMN dws.ws_finance_monthly.total_commission IS '总佣金';
COMMENT ON COLUMN dws.ws_finance_monthly.total_promotion IS '总推广费';
COMMENT ON COLUMN dws.ws_finance_monthly.total_other_fee IS '其他费用';
COMMENT ON COLUMN dws.ws_finance_monthly.total_cost IS '总成本';
COMMENT ON COLUMN dws.ws_finance_monthly.gross_profit IS '毛利润';
COMMENT ON COLUMN dws.ws_finance_monthly.net_profit IS '净利润';
COMMENT ON COLUMN dws.ws_finance_monthly.settled_amt IS '已结算金额';
COMMENT ON COLUMN dws.ws_finance_monthly.etl_time IS 'ETL 处理时间';

CREATE INDEX IF NOT EXISTS idx_dws_finance_monthly_period ON dws.ws_finance_monthly(period_year, period_month);
CREATE INDEX IF NOT EXISTS idx_dws_finance_monthly_shop ON dws.ws_finance_monthly(shop_id);


-- ============================================================
-- 第四部分：ADS 应用层（4 张表）
-- BI 报表宽表，直接对接数据可视化
-- ============================================================

CREATE SCHEMA IF NOT EXISTS ads;

-- ADS 1：交易分析报表（日粒度 + 多维度）
CREATE TABLE IF NOT EXISTS ads.rpt_trade_analysis (
    id                BIGSERIAL     PRIMARY KEY,
    report_date       DATE          NOT NULL,
    total_order_cnt   INTEGER       NOT NULL DEFAULT 0,
    paid_order_cnt    INTEGER       NOT NULL DEFAULT 0,
    paid_rate         NUMERIC(5,4),
    confirmed_cnt     INTEGER       NOT NULL DEFAULT 0,
    closed_cnt        INTEGER       NOT NULL DEFAULT 0,
    refund_cnt        INTEGER       NOT NULL DEFAULT 0,
    refund_rate       NUMERIC(5,4),
    total_order_amt   NUMERIC(18,2) NOT NULL DEFAULT 0,
    total_pay_amt     NUMERIC(18,2) NOT NULL DEFAULT 0,
    total_refund_amt  NUMERIC(18,2) NOT NULL DEFAULT 0,
    total_discount_amt NUMERIC(18,2) NOT NULL DEFAULT 0,
    total_user_cnt    INTEGER       NOT NULL DEFAULT 0,
    total_new_user_cnt INTEGER      NOT NULL DEFAULT 0,
    avg_order_amt     NUMERIC(18,2),
    avg_user_order_cnt NUMERIC(10,4),
    etl_time          TIMESTAMP     DEFAULT CURRENT_TIMESTAMP,
    UNIQUE(report_date)
);

COMMENT ON TABLE ads.rpt_trade_analysis IS 'ADS 应用层 - 交易分析报表宽表，日粒度全平台交易指标';
COMMENT ON COLUMN ads.rpt_trade_analysis.id IS '主键 ID';
COMMENT ON COLUMN ads.rpt_trade_analysis.report_date IS '报表日期';
COMMENT ON COLUMN ads.rpt_trade_analysis.total_order_cnt IS '总订单数';
COMMENT ON COLUMN ads.rpt_trade_analysis.paid_order_cnt IS '已付款订单数';
COMMENT ON COLUMN ads.rpt_trade_analysis.paid_rate IS '付款率（已付款/总订单数）';
COMMENT ON COLUMN ads.rpt_trade_analysis.confirmed_cnt IS '确认收货订单数';
COMMENT ON COLUMN ads.rpt_trade_analysis.closed_cnt IS '关闭订单数';
COMMENT ON COLUMN ads.rpt_trade_analysis.refund_cnt IS '退款订单数';
COMMENT ON COLUMN ads.rpt_trade_analysis.refund_rate IS '退款率（退款数/已付款数）';
COMMENT ON COLUMN ads.rpt_trade_analysis.total_order_amt IS '总订单金额';
COMMENT ON COLUMN ads.rpt_trade_analysis.total_pay_amt IS '总实付金额';
COMMENT ON COLUMN ads.rpt_trade_analysis.total_refund_amt IS '总退款金额';
COMMENT ON COLUMN ads.rpt_trade_analysis.total_discount_amt IS '总优惠金额';
COMMENT ON COLUMN ads.rpt_trade_analysis.total_user_cnt IS '总下单用户数（去重）';
COMMENT ON COLUMN ads.rpt_trade_analysis.total_new_user_cnt IS '新用户数（首次下单）';
COMMENT ON COLUMN ads.rpt_trade_analysis.avg_order_amt IS '客单价（总实付/总订单数）';
COMMENT ON COLUMN ads.rpt_trade_analysis.avg_user_order_cnt IS '人均订单数（总订单数/用户数）';
COMMENT ON COLUMN ads.rpt_trade_analysis.etl_time IS 'ETL 处理时间';

CREATE INDEX IF NOT EXISTS idx_ads_rpt_trade_date ON ads.rpt_trade_analysis(report_date);

-- ADS 2：商品分析报表
CREATE TABLE IF NOT EXISTS ads.rpt_product_analysis (
    id                BIGSERIAL     PRIMARY KEY,
    report_date       DATE          NOT NULL,
    prod_id           BIGINT        NOT NULL,
    prod_name         VARCHAR(256),
    cat_id            BIGINT,
    cat_name          VARCHAR(256),
    shop_id           BIGINT        NOT NULL,
    shop_name         VARCHAR(256),
    order_cnt         INTEGER       NOT NULL DEFAULT 0,
    order_user_cnt    INTEGER       NOT NULL DEFAULT 0,
    order_amt         NUMERIC(18,2) NOT NULL DEFAULT 0,
    pay_amt           NUMERIC(18,2) NOT NULL DEFAULT 0,
    refund_amt        NUMERIC(18,2) DEFAULT 0,
    refund_rate       NUMERIC(5,4),
    sale_price        NUMERIC(18,2),
    cost_price        NUMERIC(18,2),
    profit_amt        NUMERIC(18,2),
    profit_rate       NUMERIC(5,4),
    etl_time          TIMESTAMP     DEFAULT CURRENT_TIMESTAMP,
    UNIQUE(report_date, prod_id)
);

COMMENT ON TABLE ads.rpt_product_analysis IS 'ADS 应用层 - 商品分析报表宽表，含利润指标';
COMMENT ON COLUMN ads.rpt_product_analysis.id IS '主键 ID';
COMMENT ON COLUMN ads.rpt_product_analysis.report_date IS '报表日期';
COMMENT ON COLUMN ads.rpt_product_analysis.prod_id IS '商品 ID';
COMMENT ON COLUMN ads.rpt_product_analysis.prod_name IS '商品名称';
COMMENT ON COLUMN ads.rpt_product_analysis.cat_id IS '类目 ID';
COMMENT ON COLUMN ads.rpt_product_analysis.cat_name IS '类目名称';
COMMENT ON COLUMN ads.rpt_product_analysis.shop_id IS '店铺 ID';
COMMENT ON COLUMN ads.rpt_product_analysis.shop_name IS '店铺名称';
COMMENT ON COLUMN ads.rpt_product_analysis.order_cnt IS '订单数';
COMMENT ON COLUMN ads.rpt_product_analysis.order_user_cnt IS '下单用户数';
COMMENT ON COLUMN ads.rpt_product_analysis.order_amt IS '订单金额';
COMMENT ON COLUMN ads.rpt_product_analysis.pay_amt IS '实付金额';
COMMENT ON COLUMN ads.rpt_product_analysis.refund_amt IS '退款金额';
COMMENT ON COLUMN ads.rpt_product_analysis.refund_rate IS '退款率';
COMMENT ON COLUMN ads.rpt_product_analysis.sale_price IS '售价';
COMMENT ON COLUMN ads.rpt_product_analysis.cost_price IS '成本价';
COMMENT ON COLUMN ads.rpt_product_analysis.profit_amt IS '利润金额（实付-退款-成本）';
COMMENT ON COLUMN ads.rpt_product_analysis.profit_rate IS '利润率';
COMMENT ON COLUMN ads.rpt_product_analysis.etl_time IS 'ETL 处理时间';

CREATE INDEX IF NOT EXISTS idx_ads_rpt_product_date ON ads.rpt_product_analysis(report_date);
CREATE INDEX IF NOT EXISTS idx_ads_rpt_product_cat ON ads.rpt_product_analysis(cat_id);

-- ADS 3：财务报表
CREATE TABLE IF NOT EXISTS ads.rpt_finance_report (
    id                BIGSERIAL     PRIMARY KEY,
    report_date       DATE          NOT NULL,
    total_revenue     NUMERIC(18,2) NOT NULL DEFAULT 0,
    total_refund      NUMERIC(18,2) NOT NULL DEFAULT 0,
    net_revenue       NUMERIC(18,2) NOT NULL DEFAULT 0,
    total_commission  NUMERIC(18,2) NOT NULL DEFAULT 0,
    total_promotion   NUMERIC(18,2) NOT NULL DEFAULT 0,
    total_other_fee   NUMERIC(18,2) NOT NULL DEFAULT 0,
    total_cost        NUMERIC(18,2) NOT NULL DEFAULT 0,
    gross_profit      NUMERIC(18,2) NOT NULL DEFAULT 0,
    gross_margin      NUMERIC(5,4),
    net_profit        NUMERIC(18,2) NOT NULL DEFAULT 0,
    net_margin        NUMERIC(5,4),
    settled_amt       NUMERIC(18,2) DEFAULT 0,
    pending_settle_amt NUMERIC(18,2) DEFAULT 0,
    etl_time          TIMESTAMP     DEFAULT CURRENT_TIMESTAMP,
    UNIQUE(report_date)
);

COMMENT ON TABLE ads.rpt_finance_report IS 'ADS 应用层 - 财务报表宽表，日粒度平台级财务指标';
COMMENT ON COLUMN ads.rpt_finance_report.id IS '主键 ID';
COMMENT ON COLUMN ads.rpt_finance_report.report_date IS '报表日期';
COMMENT ON COLUMN ads.rpt_finance_report.total_revenue IS '总收入';
COMMENT ON COLUMN ads.rpt_finance_report.total_refund IS '总退款';
COMMENT ON COLUMN ads.rpt_finance_report.net_revenue IS '净收入（总收入-退款）';
COMMENT ON COLUMN ads.rpt_finance_report.total_commission IS '总平台佣金';
COMMENT ON COLUMN ads.rpt_finance_report.total_promotion IS '总推广费';
COMMENT ON COLUMN ads.rpt_finance_report.total_other_fee IS '其他费用';
COMMENT ON COLUMN ads.rpt_finance_report.total_cost IS '总商品成本';
COMMENT ON COLUMN ads.rpt_finance_report.gross_profit IS '毛利润';
COMMENT ON COLUMN ads.rpt_finance_report.gross_margin IS '毛利率';
COMMENT ON COLUMN ads.rpt_finance_report.net_profit IS '净利润';
COMMENT ON COLUMN ads.rpt_finance_report.net_margin IS '净利率';
COMMENT ON COLUMN ads.rpt_finance_report.settled_amt IS '已结算金额';
COMMENT ON COLUMN ads.rpt_finance_report.pending_settle_amt IS '待结算金额';
COMMENT ON COLUMN ads.rpt_finance_report.etl_time IS 'ETL 处理时间';

CREATE INDEX IF NOT EXISTS idx_ads_rpt_finance_date ON ads.rpt_finance_report(report_date);

-- ADS 4：利润分析报表
CREATE TABLE IF NOT EXISTS ads.rpt_profit_analysis (
    id                BIGSERIAL     PRIMARY KEY,
    report_date       DATE          NOT NULL,
    shop_id           BIGINT        NOT NULL,
    shop_name         VARCHAR(256),
    order_cnt         INTEGER       NOT NULL DEFAULT 0,
    total_revenue     NUMERIC(18,2) NOT NULL DEFAULT 0,
    total_cost        NUMERIC(18,2) NOT NULL DEFAULT 0,
    gross_profit      NUMERIC(18,2) NOT NULL DEFAULT 0,
    gross_margin      NUMERIC(5,4),
    total_fee         NUMERIC(18,2) NOT NULL DEFAULT 0,
    net_profit        NUMERIC(18,2) NOT NULL DEFAULT 0,
    net_margin        NUMERIC(5,4),
    profit_per_order  NUMERIC(18,2),
    etl_time          TIMESTAMP     DEFAULT CURRENT_TIMESTAMP,
    UNIQUE(report_date, shop_id)
);

COMMENT ON TABLE ads.rpt_profit_analysis IS 'ADS 应用层 - 利润分析报表，店铺维度的日利润明细';
COMMENT ON COLUMN ads.rpt_profit_analysis.id IS '主键 ID';
COMMENT ON COLUMN ads.rpt_profit_analysis.report_date IS '报表日期';
COMMENT ON COLUMN ads.rpt_profit_analysis.shop_id IS '店铺 ID';
COMMENT ON COLUMN ads.rpt_profit_analysis.shop_name IS '店铺名称';
COMMENT ON COLUMN ads.rpt_profit_analysis.order_cnt IS '订单数';
COMMENT ON COLUMN ads.rpt_profit_analysis.total_revenue IS '总收入';
COMMENT ON COLUMN ads.rpt_profit_analysis.total_cost IS '总成本';
COMMENT ON COLUMN ads.rpt_profit_analysis.gross_profit IS '毛利润';
COMMENT ON COLUMN ads.rpt_profit_analysis.gross_margin IS '毛利率';
COMMENT ON COLUMN ads.rpt_profit_analysis.total_fee IS '总费用（佣金+推广+其他）';
COMMENT ON COLUMN ads.rpt_profit_analysis.net_profit IS '净利润';
COMMENT ON COLUMN ads.rpt_profit_analysis.net_margin IS '净利率';
COMMENT ON COLUMN ads.rpt_profit_analysis.profit_per_order IS '单均利润';
COMMENT ON COLUMN ads.rpt_profit_analysis.etl_time IS 'ETL 处理时间';

CREATE INDEX IF NOT EXISTS idx_ads_rpt_profit_date ON ads.rpt_profit_analysis(report_date);
CREATE INDEX IF NOT EXISTS idx_ads_rpt_profit_shop ON ads.rpt_profit_analysis(shop_id);


-- ============================================================
-- 验证查询
-- ============================================================
-- SELECT 'ODS', COUNT(*) FROM ods.orders
-- UNION ALL SELECT 'DWD', COUNT(*) FROM dwd.fact_order
-- UNION ALL SELECT 'DWS', COUNT(*) FROM dws.ws_order_daily
-- UNION ALL SELECT 'ADS', COUNT(*) FROM ads.rpt_trade_analysis;

COMMIT;
