# DDD 战略模式

> 来源：
> - [Domain-Driven Design: The Blue Book](https://www.domainlanguage.com/ddd/blue-book/) — Eric Evans (2003)
> - [DDD Resources](https://www.domainlanguage.com/ddd/) — Domain Language (Eric Evans)
> - [Bounded Context](https://martinfowler.com/bliki/BoundedContext.html) — Martin Fowler
> - [Domain Driven Design](https://martinfowler.com/bliki/DomainDrivenDesign.html) — Martin Fowler
> - [Anti-Corruption Layer](https://docs.aws.amazon.com/prescriptive-guidance/latest/cloud-design-patterns/acl.html) — AWS
> - [Domain Analysis for Microservices](https://learn.microsoft.com/en-us/azure/architecture/microservices/model/domain-analysis) — Microsoft

## 概述

战略 DDD 模式帮助将大型系统分解为边界清晰、易于管理的部分。它们回答：**「我们如何划分复杂领域？」**

**DDD 本质上是协作性的。** 以下模式来自与领域专家的对话、白板讨论和建模会话——而非仅靠编码。

---

## 领域发现技术

### 事件风暴（Event Storming）

一种用于发现领域事件、聚合和限界上下文的研讨会技术。

```
橙色便签：领域事件（过去式："OrderPlaced"）
蓝色便签：命令（祈使式："Place Order"）
黄色便签：聚合（名词："Order"）
粉色便签：外部系统 / 策略
紫色便签：问题 / 疑问
```

**研讨会流程：**
1. **混沌探索** — 每个人添加他们所知道的事件
2. **时间线排序** — 按时间顺序排列事件
3. **识别聚合** — 将相关事件分组
4. **发现边界** — 语言发生变化之处 = 限界上下文边界
5. **暴露问题** — 标记不清晰的区域以便后续跟进

### 上下文映射研讨会

对于现有系统，映射限界上下文当前的交互方式：
1. 列出所有系统/服务
2. 识别每个系统由哪个团队负责
3. 绘制关系（上游/下游）
4. 标注关系类型（ACL、遵奉者等）
5. 识别当前集成中的痛点

---

## 通用语言（Ubiquitous Language）

DDD 的基础。开发者和领域专家之间共享的词汇，出现在：
- 代码（类名、方法名）
- 文档
- 对话
- UI 标签

### 原则

1. **每个限界上下文一种语言** — 不同上下文可能对同一词语有不同含义
2. **代码反映语言** — 使用 `Order.confirm()` 而非 `Order.setStatus("confirmed")`
3. **共同演进** — 语言变化时，代码也随之变化

### 示例

```
❌ 技术语言：
   "Set the order entity's status field to 2 and insert a record"

✅ 通用语言：
   "Confirm the order and record that it was confirmed"
```

```typescript
// ❌ 技术性，非通用语言
class Order {
  setStatus(status: number): void { this.status = status; }
}

// ✅ 通用语言
class Order {
  confirm(): void {
    if (this.status !== OrderStatus.Pending) {
      throw new OrderCannotBeConfirmedException(this.id);
    }
    this.status = OrderStatus.Confirmed;
    this.confirmedAt = new Date();
    this.addDomainEvent(new OrderConfirmed(this.id));
  }
}
```

---

## 限界上下文（Bounded Contexts）

**语义边界**，特定的领域模型在此适用。在限界上下文内，术语具有精确、无歧义的含义。

> **关键洞察：** 跨部门的一词多义（同一词语、不同含义）是自然的，并非问题。同一术语在不同上下文中含义不同是预期现象——「主导边界因素是人类文化和语言差异。」 — Martin Fowler

### 关键概念

- 每个限界上下文有**自己的通用语言**
- 每个限界上下文有**自己的模型**
- 同一现实概念在不同上下文中可能有**不同的表示**

### 示例：电商系统

```mermaid
flowchart TB
    subgraph ECommerce["电商系统"]
        subgraph Sales["销售上下文"]
            SC1["Customer: id, email, preferences"]
            SC2["Order: items, total, status"]
        end
        subgraph Shipping["物流上下文"]
            SH1["Recipient: name, address, phone"]
            SH2["Shipment: packages, carrier, trackingNo"]
        end
        subgraph Billing["账单上下文"]
            BC1["Payer: name, billingAddress, paymentMethod"]
            BC2["Invoice: lineItems, total, dueDate"]
        end
        subgraph Catalog["目录上下文"]
            CC1["Product: name, description, price"]
            CC2["（无 Customer 概念）"]
        end
    end

    style Sales fill:#3b82f6,stroke:#2563eb,color:white
    style Shipping fill:#10b981,stroke:#059669,color:white
    style Billing fill:#f59e0b,stroke:#d97706,color:white
    style Catalog fill:#8b5cf6,stroke:#7c3aed,color:white
```

**「Customer」含义不同：**
- **销售**：邮箱、偏好、订单历史
- **物流**：配送地址、电话号码
- **账单**：支付方式、账单地址

### 限界上下文 = 微服务边界

在微服务架构中，每个限界上下文通常成为独立服务：

```mermaid
flowchart LR
    subgraph Sales["销售服务"]
        S1["Orders DB"]
        S2["Order API"]
    end
    subgraph Shipping["物流服务"]
        SH1["Shipments DB"]
        SH2["Shipping API"]
    end
    subgraph Billing["账单服务"]
        B1["Invoices DB"]
        B2["Billing API"]
    end

    Sales -->|事件| Shipping
    Shipping -->|事件| Billing
    Sales -.->|集成事件| Events[("Event Bus")]
    Shipping -.-> Events
    Billing -.-> Events

    style Sales fill:#3b82f6,stroke:#2563eb,color:white
    style Shipping fill:#10b981,stroke:#059669,color:white
    style Billing fill:#f59e0b,stroke:#d97706,color:white
```

---

## 子域（Subdomains）

业务专长领域。子域是**发现**出来的，而非设计出来的。

### 类型

| 类型 | 描述 | 投入 | 示例 |
|------|-------------|------------|---------|
| **核心（Core）** | 竞争优势 | 高 | 商品推荐引擎 |
| **支撑（Supporting）** | 必要但非独特 | 中 | 订单管理 |
| **通用（Generic）** | 商品化，购买/外包 | 低 | 邮件发送、支付 |

### 识别问题

1. 我们与竞争对手有何不同？ → **核心**
2. 我们需要但非专长的领域是什么？ → **支撑**
3. 大家以相同方式需要的功能是什么？ → **通用**

### 示例：电商

```mermaid
flowchart TB
    subgraph Subdomains["子域"]
        subgraph Core["核心"]
            C1["商品搜索与推荐"]
            C2["定价引擎"]
            C3["个性化"]
        end
        subgraph Supporting["支撑"]
            S1["订单管理"]
            S2["库存"]
            S3["客户支持"]
            S4["报表"]
        end
        subgraph Generic["通用"]
            G1["Authentication (Auth0)"]
            G2["Payments (Stripe)"]
            G3["Email (SendGrid)"]
            G4["File storage (S3)"]
        end
    end

    Core --> CoreStrat["自研\n最佳开发者"]
    Supporting --> SuppStrat["自研或采购\n稳健但简单"]
    Generic --> GenStrat["使用第三方\n不要重复造轮子"]

    style Core fill:#ef4444,stroke:#dc2626,color:white
    style Supporting fill:#f59e0b,stroke:#d97706,color:white
    style Generic fill:#6b7280,stroke:#4b5563,color:white
```

---

## 上下文映射（Context Mapping）

描述限界上下文之间的关系。

### 关系模式

#### 伙伴关系（Partnership）
两个上下文同进退。团队紧密协调。

```mermaid
flowchart LR
    A["上下文 A"] <-->|"伙伴关系\n联合规划\n共同成功"| B["上下文 B"]

    style A fill:#3b82f6,stroke:#2563eb,color:white
    style B fill:#3b82f6,stroke:#2563eb,color:white
```

#### 共享内核（Shared Kernel）
两个上下文共享领域模型的子集。

```mermaid
flowchart LR
    subgraph A["上下文 A"]
        SK["共享内核"]
    end
    subgraph B["上下文 B"]
        B1[" "]
    end

    SK <-->|共享| B

    style A fill:#3b82f6,stroke:#2563eb,color:white
    style B fill:#10b981,stroke:#059669,color:white
    style SK fill:#f59e0b,stroke:#d97706,color:white
```

**警告：** 共享内核会产生耦合。应谨慎使用。

#### 客户-供应商（Customer-Supplier）
上游上下文提供下游所需的内容。

```mermaid
flowchart LR
    U["上游\n（供应商）"] -->|"提供 API"| D["下游\n（客户）"]

    style U fill:#3b82f6,stroke:#2563eb,color:white
    style D fill:#10b981,stroke:#059669,color:white
```

#### 遵奉者（Conformist）
下游遵奉上游模型，无协商能力。

```mermaid
flowchart LR
    U["上游\n（独裁者）"] -->|"接受或放弃"| D["下游\n（遵奉者）\n使用对方模型"]

    style U fill:#ef4444,stroke:#dc2626,color:white
    style D fill:#6b7280,stroke:#4b5563,color:white
```

**示例：** 与第三方 API 集成（Stripe、AWS）。

#### 防腐层（Anti-Corruption Layer, ACL）
翻译层，保护你的模型免受外部模型影响。

```mermaid
flowchart LR
    Ext["外部\n上下文"] --> ACL["ACL\n翻译器 + 适配器"]
    ACL --> Your["你的\n上下文"]

    ACL -.->|"将外部模型\n翻译为你的模型"| Note[" "]

    style Ext fill:#ef4444,stroke:#dc2626,color:white
    style ACL fill:#f59e0b,stroke:#d97706,color:white
    style Your fill:#10b981,stroke:#059669,color:white
    style Note fill:none,stroke:none
```

**适用场景：**
- 与遗留系统集成
- 与第三方 API 集成
- 外部模型混乱或设计不佳

```typescript
// 防腐层示例
// infrastructure/external/stripe/stripe_payment_acl.ts

import Stripe from 'stripe';
import { Payment, PaymentStatus } from '@/domain/payment/payment';
import { Money } from '@/domain/shared/money';

export class StripePaymentACL {
  constructor(private readonly stripe: Stripe) {}

  async createPayment(payment: Payment): Promise<string> {
    const paymentIntent = await this.stripe.paymentIntents.create({
      amount: payment.amount.cents,
      currency: payment.amount.currency.toLowerCase(),
      metadata: {
        orderId: payment.orderId.value,
        customerId: payment.customerId.value,
      },
    });

    return paymentIntent.id;
  }

  translateStatus(stripeStatus: string): PaymentStatus {
    const mapping: Record<string, PaymentStatus> = {
      'requires_payment_method': PaymentStatus.Pending,
      'requires_confirmation': PaymentStatus.Pending,
      'requires_action': PaymentStatus.Pending,
      'processing': PaymentStatus.Processing,
      'succeeded': PaymentStatus.Completed,
      'canceled': PaymentStatus.Cancelled,
      'requires_capture': PaymentStatus.Authorized,
    };

    return mapping[stripeStatus] ?? PaymentStatus.Unknown;
  }

  translateWebhook(event: Stripe.Event): DomainEvent | null {
    switch (event.type) {
      case 'payment_intent.succeeded':
        const intent = event.data.object as Stripe.PaymentIntent;
        return new PaymentCompleted(
          PaymentId.from(intent.metadata.orderId),
          Money.fromCents(intent.amount, intent.currency.toUpperCase())
        );
      case 'payment_intent.payment_failed':
        return null;
      default:
        return null;
    }
  }
}
```

#### 开放主机服务 / 发布语言（Open Host Service / Published Language）
暴露定义良好的协议以供集成。

```mermaid
flowchart TB
    subgraph OHS["开放主机服务"]
        PL["发布语言\n（REST API、gRPC、Events Schema）"]
        BC["你的限界上下文"]
    end

    PL --> A["消费者 A"]
    PL --> B["消费者 B"]
    PL --> C["消费者 C"]

    style OHS fill:#3b82f6,stroke:#2563eb,color:white
    style PL fill:#10b981,stroke:#059669,color:white
    style A fill:#6b7280,stroke:#4b5563,color:white
    style B fill:#6b7280,stroke:#4b5563,color:white
    style C fill:#6b7280,stroke:#4b5563,color:white
```

---

## 上下文映射图

所有限界上下文及其关系的可视化表示：

```mermaid
flowchart TB
    Identity["身份上下文\n（通用 - Auth0）"]
    Legacy["遗留目录\n（Legacy）"]
    Sales["销售上下文\n（核心）"]
    Shipping["物流上下文\n（支撑）"]
    Billing["账单上下文\n（支撑）"]
    Stripe["Stripe 网关\n（通用）"]

    Identity -->|遵奉者| Sales
    Legacy -->|防腐层| Sales
    Sales <-->|客户-供应商| Shipping
    Sales -->|开放主机服务| Billing
    Billing -->|遵奉者| Stripe

    style Identity fill:#6b7280,stroke:#4b5563,color:white
    style Legacy fill:#9ca3af,stroke:#6b7280,color:white
    style Sales fill:#ef4444,stroke:#dc2626,color:white
    style Shipping fill:#f59e0b,stroke:#d97706,color:white
    style Billing fill:#f59e0b,stroke:#d97706,color:white
    style Stripe fill:#6b7280,stroke:#4b5563,color:white
```

---

## 集成模式

### 用于上下文集成的领域事件

```typescript
interface OrderPlaced {
  eventType: 'sales.order.placed';
  orderId: string;
  customerId: string;
  items: Array<{ productId: string; quantity: number; price: number }>;
  total: number;
  shippingAddress: Address;
  occurredAt: string;
}

class ShippingOrderPlacedHandler {
  async handle(event: OrderPlaced): Promise<void> {
    const shipment = Shipment.create({
      orderId: ShipmentOrderId.from(event.orderId),
      recipient: Recipient.fromAddress(event.shippingAddress),
      packages: this.calculatePackages(event.items),
    });

    await this.shipmentRepository.save(shipment);
  }
}

class BillingOrderPlacedHandler {
  async handle(event: OrderPlaced): Promise<void> {
    const invoice = Invoice.create({
      orderId: InvoiceOrderId.from(event.orderId),
      customerId: BillingCustomerId.from(event.customerId),
      lineItems: event.items.map(item => ({
        description: `Product ${item.productId}`,
        quantity: item.quantity,
        unitPrice: Money.fromNumber(item.price),
      })),
      total: Money.fromNumber(event.total),
    });

    await this.invoiceRepository.save(invoice);
  }
}
```

### 事件 Schema 注册表

定义并版本化集成事件 Schema：

```json
{
  "$schema": "http://json-schema.org/draft-07/schema#",
  "$id": "https://api.company.com/events/sales/order-placed/v1.json",
  "title": "OrderPlaced",
  "description": "Published when an order is successfully placed",
  "type": "object",
  "required": ["eventType", "eventId", "orderId", "occurredAt"],
  "properties": {
    "eventType": { "const": "sales.order.placed" },
    "eventId": { "type": "string", "format": "uuid" },
    "orderId": { "type": "string", "format": "uuid" },
    "customerId": { "type": "string", "format": "uuid" },
    "total": { "type": "number", "minimum": 0 },
    "occurredAt": { "type": "string", "format": "date-time" }
  }
}
```

---

## 战略设计检查清单

- [ ] 与领域专家一起识别通用语言术语
- [ ] 映射子域（核心、支撑、通用）
- [ ] 定义限界上下文边界
- [ ] 记录带关系的上下文映射图
- [ ] 为外部系统设计防腐层
- [ ] 定义集成事件 Schema
- [ ] 确保每个上下文有独立的数据存储
