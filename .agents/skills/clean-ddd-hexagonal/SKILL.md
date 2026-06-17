---
name: clean-ddd-hexagonal
description: 在设计 API、微服务或可扩展后端结构时主动应用。触发词：DDD、Clean Architecture、Hexagonal、端口与适配器、实体、值对象、领域事件、CQRS、事件溯源、仓库模式、用例、洋葱架构、Outbox 模式、聚合根、防腐层。在处理领域模型、聚合、仓库或有界上下文时使用。Clean Architecture + DDD + Hexagonal 模式，语言无关（Go、Rust、Python、TypeScript、Java、C#）。
---

# Clean Architecture + DDD + Hexagonal

结合 DDD 战术模式、Clean Architecture 依赖规则与 Hexagonal 端口/适配器，构建可维护、可测试的后端架构。

本 skill 是多种相关架构传统的**观点性综合**，并非单一权威架构模型。回答设计问题时，应回到对应原始来源：DDD 用于领域建模，Hexagonal Architecture 用于端口/适配器，Clean Architecture 用于依赖方向，Onion Architecture 用于以领域为中心的分层，CQRS/Event Sourcing 仅用于特定读写或时序需求。

## 何时使用（以及何时不用）

| 适用场景 | 不适用场景 |
|----------|-----------|
| 业务规则复杂的领域 | 简单 CRUD、业务规则少 |
| 长期维护的系统（数年） | 原型、MVP、一次性代码 |
| 5 人以上团队 | 个人或小团队（1-2 人） |
| 多入口（API、CLI、事件） | 单一入口、简单 API |
| 需要替换基础设施（DB、消息队列） | 基础设施固定、不太可能变更 |
| 要求高测试覆盖率 | 快速脚本、内部工具 |

**从简单开始，仅在需要时演进复杂度。** 大多数系统不需要完整的 CQRS 或 Event Sourcing。

## 模式边界

| 模式 | 核心问题 | 适用场景 | 不应视为 |
|------|----------|----------|----------|
| **DDD** | 如何建模复杂业务领域？ | 通用语言、有界上下文、聚合、值对象 | 单独的文件夹结构 |
| **Hexagonal Architecture** | 应用如何与外部世界交互？ | 端口、驱动适配器、被驱动适配器、可测试应用核心 | 必须有六边或固定包布局 |
| **Clean Architecture** | 依赖应指向哪个方向？ | 向内依赖规则、用例边界、框架无关 | 通用的四层文件夹模板 |
| **Onion Architecture** | 如何保持领域模型居中？ | 以领域为中心的分层与依赖倒置 | Clean/Hexagonal 已解决问题时的额外要求 |
| **CQRS** | 读写是否需要不同模型？ | 读写负载差异大的有界上下文 | 默认的应用架构 |
| **Event Sourcing** | 是否需要从完整事件历史推导状态？ | 审计、时序查询、可重放工作流 | CRUD 系统的默认持久化方式 |

## 关键：依赖规则

依赖**只向内**。外层依赖内层，内层绝不依赖外层。

```
Infrastructure → Application → Domain
   (适配器)        (用例)        (核心)
```

**需警惕的违规：**
- Domain 层导入数据库/HTTP 库
- 在本架构风格中，Controller 直接调用 Repository 而非应用用例
- Entity 依赖 Application Service

**设计验证：** "让你的应用在没有 UI 或数据库的情况下也能运行" — Alistair Cockburn。若能在测试中无基础设施运行领域逻辑，则边界正确。

## 快速决策树

### "这段代码放哪里？"

```
放哪里？
├─ 纯业务逻辑、无 I/O              → domain/
├─ 编排领域逻辑且有副作用            → application/
├─ 与外部系统交互                    → infrastructure/
├─ 定义如何交互（接口）              → port（domain 或 application）
└─ 实现某个 port                     → adapter（infrastructure）
```

### "这是 Entity 还是 Value Object？"

```
Entity 还是 Value Object？
├─ 有唯一标识且持久存在              → Entity
├─ 仅由属性定义                      → Value Object
├─ "是同一个东西吗？"                → Entity（按标识比较）
└─ "值相同吗？"                      → Value Object（结构相等）
```

### "这应该是一个独立的 Aggregate 吗？"

```
聚合边界？
├─ 必须在同一事务中保持一致          → 同一聚合
├─ 可以最终一致                      → 独立聚合
├─ 仅通过 ID 引用                    → 独立聚合
└─ 聚合内实体 >10 个                 → 拆分
```

**规则：** 每个事务一个聚合。跨聚合一致性通过领域事件（最终一致）实现。

## 目录结构

```
src/
├── domain/                    # 核心业务逻辑（无外部依赖）
│   ├── {aggregate}/
│   │   ├── entity              # 聚合根 + 子实体
│   │   ├── value_objects       # 不可变值类型
│   │   ├── events              # 领域事件
│   │   ├── repository          # DDD 仓库接口（被驱动端口）
│   │   └── services            # 领域服务（无状态逻辑）
│   └── shared/
│       └── errors              # 领域错误
├── application/               # 用例 / 应用服务
│   ├── {use-case}/
│   │   ├── command             # Command/Query DTO
│   │   ├── handler             # 用例实现
│   │   └── port                # 驱动端口接口
│   └── shared/
│       └── unit_of_work        # 事务抽象
├── infrastructure/            # 适配器（外部关注点）
│   ├── persistence/           # 数据库适配器
│   ├── messaging/             # 消息队列适配器
│   ├── http/                  # REST/GraphQL 适配器（驱动）
│   └── config/
│       └── di                  # 依赖注入 / 组合根
└── main                        # 启动 / 入口
```

**端口放置：** 本 skill 默认采用 DDD 中心化布局，聚合仓库接口放在 `domain/{aggregate}/repository`。更严格的 Hexagonal 布局可将被驱动端口放在 `application/ports/driven/`。每个代码库选一种约定，并保持依赖规则不变。

## DDD 构建块

| 模式 | 用途 | 层级 | 关键规则 |
|------|------|------|----------|
| **Entity** | 标识 + 行为 | Domain | 按 ID 判等 |
| **Value Object** | 不可变数据 | Domain | 按值判等，无 setter |
| **Aggregate** | 一致性边界 | Domain | 外部只引用聚合根 |
| **Domain Event** | 变更记录 | Domain | 过去时命名（`OrderPlaced`） |
| **Repository** | 持久化抽象 | Domain（端口） | 按聚合，不按表 |
| **Domain Service** | 无状态逻辑 | Domain | 逻辑不适合放在实体时 |
| **Application Service** | 编排 | Application | 协调领域 + 基础设施 |

## 反模式（关键）

| 反模式 | 问题 | 修复 |
|--------|------|------|
| **贫血领域模型** | 实体只是数据袋，逻辑在 Service | 将行为移入实体 |
| **每个 Entity 一个 Repository** | 破坏聚合边界 | 每个**聚合**一个 Repository |
| **基础设施泄漏** | Domain 导入 DB/HTTP 库 | Domain 零外部依赖 |
| **上帝聚合** | 实体过多、事务慢 | 拆分为更小聚合 |
| **跳过用例** | Controller 直接调 Repository | 通过 Application 用例路由 |
| **CRUD 思维** | 建模数据而非行为 | 建模业务操作 |
| **过早 CQRS** | 未需要就加复杂度 | 从简单读写开始，按需演进 |
| **跨聚合事务** | 一个事务修改多个聚合 | 用领域事件保证一致性 |

## 实现顺序

1. **发现领域** — Event Storming、与领域专家对话
2. **建模领域** — Entity、Value Object、Aggregate（无基础设施）
3. **定义端口** — Repository 接口、外部服务接口
4. **实现用例** — 编排领域的 Application Service
5. **最后加适配器** — HTTP、数据库、消息实现

**DDD 是协作式的。** 与领域专家的建模会议与代码模式同等重要。

## 参考文档

| 文件 | 用途 |
|------|------|
| [references/分层结构.md](references/分层结构.md) | 完整分层规范 |
| [references/DDD战略模式.md](references/DDD战略模式.md) | 有界上下文、上下文映射 |
| [references/DDD战术模式.md](references/DDD战术模式.md) | Entity、Value Object、Aggregate（伪代码） |
| [references/六边形架构.md](references/六边形架构.md) | 端口、适配器、命名 |
| [references/CQRS与领域事件.md](references/CQRS与领域事件.md) | 命令/查询分离、事件 |
| [references/测试模式.md](references/测试模式.md) | 单元、集成、架构测试 |
| [references/速查表.md](references/速查表.md) | 快速决策指南 |

## 来源

### 主要来源
- [Hexagonal Architecture](https://alistair.cockburn.us/hexagonal-architecture/) — Alistair Cockburn (2005)
- [Domain-Driven Design: The Blue Book](https://www.domainlanguage.com/ddd/blue-book/) — Eric Evans (2003)
- [The Clean Architecture](https://blog.cleancoder.com/uncle-bob/2012/08/13/the-clean-architecture.html) — Robert C. Martin (2012)
- [Onion Architecture](https://jeffreypalermo.com/2008/07/the-onion-architecture-part-1/) — Jeffrey Palermo (2008)
- [Implementing Domain-Driven Design](https://openlibrary.org/works/OL17392277W) — Vaughn Vernon (2013)

### 主要模式参考
- [CQRS](https://martinfowler.com/bliki/CQRS.html) — Martin Fowler
- [Event Sourcing](https://martinfowler.com/eaaDev/EventSourcing.html) — Martin Fowler
- [Repository Pattern](https://martinfowler.com/eaaCatalog/repository.html) — Martin Fowler (PoEAA)
- [Unit of Work](https://martinfowler.com/eaaCatalog/unitOfWork.html) — Martin Fowler (PoEAA)
- [Bounded Context](https://martinfowler.com/bliki/BoundedContext.html) — Martin Fowler
- [Transactional Outbox](https://microservices.io/patterns/data/transactional-outbox.html) — microservices.io
- [Effective Aggregate Design](https://www.dddcommunity.org/library/vernon_2011/) — Vaughn Vernon

### 实现指南
- [Microsoft: DDD + CQRS Microservices](https://learn.microsoft.com/en-us/dotnet/architecture/microservices/microservice-ddd-cqrs-patterns/)
- [Domain Events](https://udidahan.com/2009/06/14/domain-events-salvation/) — Udi Dahan

### 补充综合
- [Clean Architecture: Standing on the Shoulders of Giants](https://herbertograca.com/2017/09/28/clean-architecture-standing-on-the-shoulders-of-giants/) — Herberto Graça
- [Explicit Architecture](https://herbertograca.com/2017/11/16/explicit-architecture-01-ddd-hexagonal-onion-clean-cqrs-how-i-put-it-all-together/) — Herberto Graça（观点性综合，非权威来源）
- [Get Your Hands Dirty on Clean Architecture](https://reflectoring.io/book/) — Tom Hombergs
