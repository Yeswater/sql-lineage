# DDD 战术模式

> 来源：
> - [Domain-Driven Design: The Blue Book](https://www.domainlanguage.com/ddd/blue-book/) — Eric Evans (2003)
> - [Implementing Domain-Driven Design](https://openlibrary.org/works/OL17392277W) — Vaughn Vernon (2013)
> - [Effective Aggregate Design](https://www.dddcommunity.org/library/vernon_2011/) — Vaughn Vernon
> - [Repository Pattern](https://martinfowler.com/eaaCatalog/repository.html) — Martin Fowler (PoEAA)

## 构建块概览

```mermaid
flowchart TB
    subgraph Aggregate["聚合"]
        subgraph AggRoot["聚合根（实体）"]
            E1["实体"]
            E2["实体"]
            VO1["值对象"]
            VO2["值对象"]
            DE["领域事件"]
        end
    end

    Aggregate -->|仓库| Persistence[("持久化")]

    style Aggregate fill:#3b82f6,stroke:#2563eb,color:white
    style AggRoot fill:#10b981,stroke:#059669,color:white
    style Persistence fill:#6b7280,stroke:#4b5563,color:white
```

---

## 实体（Entity）

具有**标识**、随时间持续存在的对象。两个实体若标识相同，则视为相等，与属性值无关。

### 特征

- 拥有唯一标识符
- 标识在整个生命周期内保持不变
- 属性可变，但仍是同一实体
- 包含行为（而非仅数据）

### 模式

```
abstract class Entity<ID>:
    id: ID

    equals(other: Entity<ID>) -> bool:
        return this.id == other.id

class OrderItem extends Entity<OrderItemId>:
    productId: ProductId
    quantity: Quantity
    unitPrice: Money

    static create(productId, quantity, unitPrice) -> OrderItem:
        return new OrderItem(
            id: OrderItemId.generate(),
            productId: productId,
            quantity: quantity,
            unitPrice: unitPrice
        )

    increaseQuantity(amount: int):
        this.quantity = this.quantity.add(amount)

    subtotal() -> Money:
        return this.unitPrice.multiply(this.quantity.value)
```

---

## 值对象（Value Object）

由**属性**定义、而非由标识定义的对象。两个值对象若所有属性相等，则视为相等。

### 特征

- 不可变（无 setter）
- 无标识
- 按值相等（比较全部属性）
- 自校验
- 方法无副作用

### 常见值对象

| 值对象 | 属性 | 校验规则 |
|--------------|-----------|------------|
| Money | amount, currency | amount >= 0 |
| Email | address | 有效邮箱格式 |
| Address | street, city, zip, country | 必填字段 |
| DateRange | start, end | start <= end |
| Quantity | value | value > 0 |

### 模式

```
abstract class ValueObject<Props>:
    props: Props

    equals(other: ValueObject<Props>) -> bool:
        return deepEqual(this.props, other.props)

class Money extends ValueObject<{amount, currency}>:

    static create(amount, currency) -> Money:
        guard: amount >= 0
        guard: currency in SUPPORTED_CURRENCIES
        return new Money({amount, currency})

    static zero(currency = "USD") -> Money:
        return Money.create(0, currency)

    add(other: Money) -> Money:
        guard: this.currency == other.currency
        return Money.create(this.amount + other.amount, this.currency)

    subtract(other: Money) -> Money:
        guard: this.currency == other.currency
        return Money.create(this.amount - other.amount, this.currency)

    multiply(factor: number) -> Money:
        return Money.create(this.amount * factor, this.currency)

class Email extends ValueObject<{value}>:

    static create(email: string) -> Email:
        normalized = email.lowercase().trim()
        guard: isValidEmailFormat(normalized)
        return new Email({value: normalized})

    domain() -> string:
        return this.value.split("@")[1]

class OrderId extends ValueObject<{value}>:

    static generate() -> OrderId:
        return new OrderId({value: generateUUID()})

    static from(value: string) -> OrderId:
        guard: value is not empty
        return new OrderId({value})
```

---

## 聚合（Aggregate）

作为数据变更单一单元处理的一组实体与值对象。具有**一致性边界**。

### 规则

1. **一个聚合根** — 所有修改的唯一入口
2. **仅通过 ID 引用** — 聚合之间只通过标识引用，禁止直接持有对象引用
3. **事务边界** — 一个事务只修改一个聚合（聚合之间采用最终一致性）
4. **边界内不变量** — 聚合保证自身一致性
5. **小聚合优先** — 倾向更小而非更大

### 聚合规模启发式

| 指标 | 健康 | 警告 | 行动 |
|--------|---------|---------|--------|
| 每个聚合的实体数 | 1-5 | 6-10 | >10：拆分 |
| 聚合根代码行数 | <500 | 500-1000 | >1000：拆分 |
| 事务锁持有时间 | <100ms | 100-500ms | >500ms：拆分 |
| 并发修改冲突 | 罕见 | 偶尔 | 频繁：拆分 |

**可自问的问题：**
- 部分能否最终一致？→ 拆成独立聚合
- 是否总是一起变更？→ 同一聚合
- 是否存在独立生命周期？→ 拆成独立聚合

### 设计指南

**良好：小聚合**

```mermaid
flowchart LR
    subgraph Order["Order 聚合"]
        O["Order"]
        OI["OrderItems（内嵌）"]
    end
    subgraph Customer["Customer 聚合"]
        C["Customer（独立）"]
    end
    subgraph Product["Product 聚合"]
        P["Product（独立）"]
    end

    Order -.->|customerId| Customer
    Order -.->|productId| Product

    style Order fill:#10b981,stroke:#059669,color:white
    style Customer fill:#3b82f6,stroke:#2563eb,color:white
    style Product fill:#3b82f6,stroke:#2563eb,color:white
```

*仅通过 ID 引用*

**不良：上帝聚合**

```mermaid
flowchart TB
    subgraph GodOrder["Order（上帝聚合）"]
        O2["Order"]
        C2["Customer（内嵌）"]
        P2["Products（内嵌）"]
        SA["ShippingAddress（内嵌）"]
    end

    style GodOrder fill:#ef4444,stroke:#dc2626,color:white
```

*过大、变更理由过多、易产生争用*

### 模式

```
abstract class AggregateRoot<ID> extends Entity<ID>:
    domainEvents: List<DomainEvent> = []
    version: int = 0

    addDomainEvent(event: DomainEvent):
        this.domainEvents.append(event)

    clearDomainEvents():
        this.domainEvents = []

class Order extends AggregateRoot<OrderId>:
    customerId: CustomerId
    items: List<OrderItem> = []
    status: OrderStatus
    shippingAddress: Address | null
    createdAt: DateTime

    static create(customerId: CustomerId) -> Order:
        order = new Order(
            id: OrderId.generate(),
            customerId: customerId,
            status: DRAFT,
            createdAt: now()
        )
        order.addDomainEvent(OrderCreated{orderId, customerId})
        return order

    static reconstitute(id, customerId, items, status, ...) -> Order:
        order = new Order(...)
        return order

    addItem(productId, quantity, unitPrice):
        guard: status != CANCELLED
        guard: status != SHIPPED
        guard: quantity > 0

        existingItem = this.items.find(i => i.productId == productId)
        if existingItem:
            existingItem.increaseQuantity(quantity)
        else:
            this.items.append(OrderItem.create(productId, quantity, unitPrice))

        this.addDomainEvent(OrderItemAdded{orderId, productId, quantity})

    removeItem(productId):
        guard: status != CANCELLED
        guard: status != SHIPPED
        guard: item exists

        this.items.remove(productId)
        this.addDomainEvent(OrderItemRemoved{orderId, productId})

    confirm():
        guard: status == DRAFT
        guard: items.length > 0
        guard: shippingAddress != null

        this.status = CONFIRMED
        this.addDomainEvent(OrderConfirmed{orderId, total})

    ship(trackingNumber):
        guard: status == CONFIRMED

        this.status = SHIPPED
        this.addDomainEvent(OrderShipped{orderId, trackingNumber})

    cancel(reason: string):
        guard: status not in [SHIPPED, DELIVERED]

        this.status = CANCELLED
        this.addDomainEvent(OrderCancelled{orderId, reason})

    total() -> Money:
        return this.items.reduce((sum, item) => sum.add(item.subtotal()), Money.zero())

    itemCount() -> int:
        return this.items.reduce((sum, item) => sum + item.quantity.value, 0)
```

---

## 仓库（Repository）

以类似集合的方式访问聚合，抽象持久化细节。

### 规则

1. **每个聚合一个仓库** — 不是每个实体或每张表一个
2. **领域接口** — 接口在领域层，实现在基础设施层
3. **以聚合为中心** — 保存/加载整个聚合
4. **不含查询逻辑** — 复杂查询属于独立的读模型

### 模式

```
interface OrderRepository:
    findById(id: OrderId) -> Order | null
    findByCustomerId(customerId: CustomerId) -> List<Order>
    save(order: Order)
    delete(order: Order)
    nextId() -> OrderId

interface Repository<T extends AggregateRoot<ID>, ID>:
    findById(id: ID) -> T | null
    save(aggregate: T)
    delete(aggregate: T)
```

### 常见错误

**错误：按实体建仓库**

```
interface OrderItemRepository:
    findByOrderId(orderId) -> List<OrderItem>
    save(item: OrderItem)
```

**错误：在仓库中写查询方法**

```
interface OrderRepository:
    findByStatus(status) -> List<Order>
    findByDateRange(start, end)
    countByCustomer(customerId)
```

**正确：以聚合为中心 + 独立读模型**

```
interface OrderRepository:
    findById(id: OrderId) -> Order | null
    save(order: Order)

interface OrderReadModel:
    findByStatus(status) -> List<OrderSummaryDTO>
    findByDateRange(start, end) -> List<OrderSummaryDTO>
    countByCustomer(customerId) -> int
```

---

## 领域事件（Domain Event）

记录领域中发生的、具有业务意义的事件。

### 特征

- 不可变
- 过去式命名（`OrderPlaced`，而非 `PlaceOrder`）
- 包含消费者所需数据
- 记录发生时间戳

### 模式

```
abstract class DomainEvent:
    eventId: string = generateUUID()
    occurredAt: DateTime = now()
    abstract eventType: string

    abstract toPayload() -> Map

class OrderCreated extends DomainEvent:
    eventType = "order.created"
    orderId: OrderId
    customerId: CustomerId

    toPayload():
        return {orderId: orderId.value, customerId: customerId.value}

class OrderConfirmed extends DomainEvent:
    eventType = "order.confirmed"
    orderId: OrderId
    total: Money

    toPayload():
        return {orderId: orderId.value, total: {amount, currency}}

class OrderShipped extends DomainEvent:
    eventType = "order.shipped"
    orderId: OrderId
    trackingNumber: TrackingNumber
```

---

## 领域服务（Domain Service）

不适合放在实体或值对象内的无状态操作。

### 适用场景

- 操作涉及多个聚合
- 操作需要外部信息
- 重要业务逻辑无法归属单一实体

### 模式

```
interface PricingService:
    calculateDiscount(order: Order, customer: Customer) -> Money

class PricingServiceImpl implements PricingService:

    calculateDiscount(order, customer) -> Money:
        discount = Money.zero()

        if order.itemCount() > 10:
            discount = discount.add(order.total().multiply(0.05))

        if customer.isVIP:
            discount = discount.add(order.total().multiply(0.10))

        maxDiscount = order.total().multiply(0.20)
        return min(discount, maxDiscount)

interface ShippingCostCalculator:
    calculate(items: List<OrderItem>, destination: Address) -> Money

class ShippingCostCalculatorImpl implements ShippingCostCalculator:

    calculate(items, destination) -> Money:
        baseRate = Money.create(5.99, "USD")
        perItemRate = Money.create(1.50, "USD")

        total = baseRate.add(perItemRate.multiply(items.length))

        if destination.country != "US":
            total = total.add(Money.create(15.00, "USD"))

        return total
```

---

## 工厂（Factory）

封装复杂的聚合/实体创建逻辑。

### 适用场景

- 创建逻辑复杂
- 创建时需强制不变量
- 需要创建对象图

### 模式

```
interface OrderFactory:
    createFromCart(cart: Cart, customer: Customer) -> Order

class OrderFactoryImpl implements OrderFactory:
    pricingService: PricingService

    createFromCart(cart, customer) -> Order:
        guard: not cart.isEmpty

        order = Order.create(customer.id)

        for cartItem in cart.items:
            order.addItem(
                cartItem.productId,
                Quantity.create(cartItem.quantity),
                cartItem.unitPrice
            )

        if customer.defaultAddress:
            order.setShippingAddress(customer.defaultAddress)

        return order
```

---

## 规约模式（Specification Pattern）

封装用于查询或校验的业务规则。

```
interface Specification<T>:
    isSatisfiedBy(candidate: T) -> bool
    and(other: Specification<T>) -> Specification<T>
    or(other: Specification<T>) -> Specification<T>
    not() -> Specification<T>

class OrderOverValueSpec implements Specification<Order>:
    minValue: Money

    isSatisfiedBy(order) -> bool:
        return order.total().amount >= minValue.amount

class OrderHasItemsSpec implements Specification<Order>:

    isSatisfiedBy(order) -> bool:
        return order.items.length > 0

canShipFree = OrderOverValueSpec(Money.create(100, "USD"))
    .and(OrderHasItemsSpec())

if canShipFree.isSatisfiedBy(order):
    applyFreeShipping()
```
