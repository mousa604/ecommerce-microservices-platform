# MousaMart Architecture

MousaMart is an e-commerce platform built as **13 independently deployable Spring Boot modules**
(10 business services and 3 infrastructure services), each business service owning its own MySQL database.
Everything runs with one command: `docker compose up -d`.

| Layer | Modules | Notes |
|---|---|---|
| Edge | API Gateway `:8080` | Spring Cloud Gateway (WebFlux), JWT validation, CORS, `lb://` routing |
| Platform | Config Server `:8888`, Discovery Server `:8761` | Central config from `config-repo`, Eureka service registry |
| Business | Identity `:8081`, Catalog `:8082`, Inventory `:8083`, Cart `:8084`, Order `:8085`, Payment `:8086`, Notification `:8087`, Review `:8088`, Seller `:8089`, User `:8090` | REST APIs, JPA, Spring Security resource servers |
| Data and messaging | MySQL 8.4, RabbitMQ 3.13 | Database per service, topic exchange with dead-letter queue |

## 1. System overview

```mermaid
flowchart LR
    client([Web / Mobile client])
    gw["<b>API Gateway</b> :8080<br/>JWT validation · routing · CORS"]
    svc["<b>10 business services</b><br/>identity · user · seller · catalog · inventory<br/>cart · order · payment · notification · review"]

    cfg["Config Server :8888<br/>reads config-repo"]
    eureka["Discovery Server :8761<br/>Eureka"]
    mq{{"RabbitMQ<br/>events + dead-letter queue"}}
    db[("MySQL 8.4<br/>one database per service")]

    client -->|HTTPS + JWT| gw
    gw -->|"lb:// routes"| svc
    gw -.->|service lookup| eureka
    svc -.->|fetch config| cfg
    svc -.->|register| eureka
    svc -->|own schema| db
    svc -.->|async events| mq
```

## 2. Service dependencies

Synchronous calls are plain REST (Spring `RestClient`). Asynchronous notifications go through RabbitMQ.
The User service is standalone (profiles and addresses).

```mermaid
flowchart LR
    identity["Identity"]
    seller["Seller"]
    catalog["Catalog"]
    inventory["Inventory"]
    cart["Cart"]
    order["Order<br/>saga orchestrator"]
    payment["Payment"]
    review["Review"]
    notification["Notification"]
    mq{{"RabbitMQ"}}
    user["User"]

    seller -->|"grant SELLER role"| identity
    catalog -->|"verify seller"| seller
    cart -->|"product info"| catalog
    cart -->|"stock info"| inventory
    order -->|"read / clear cart"| cart
    order -->|"product + price"| catalog
    order -->|"reserve / commit / release<br/>retry + circuit breaker"| inventory
    order -->|"create payment"| payment
    payment -->|"payment result"| order
    review -->|"verify purchase"| order
    order -.->|"ORDER_CONFIRMED<br/>PAYMENT_FAILED"| mq
    mq -.-> notification
```

## 3. Checkout flow (Place Order Saga)

The Order service is the **orchestrator** of the checkout saga. It talks to the other services over REST,
keeps the saga state in its own database, and compensates when a step fails.

```mermaid
sequenceDiagram
    autonumber
    actor C as Client
    participant GW as API Gateway
    participant O as Order
    participant CA as Cart
    participant CT as Catalog
    participant I as Inventory
    participant P as Payment
    participant MQ as RabbitMQ
    participant N as Notification

    C->>GW: POST /api/v1/orders/checkout<br/>(JWT + Idempotency-Key)
    GW->>O: forward (JWT verified)
    O->>O: same Idempotency-Key already used?
    O->>CA: GET /api/v1/cart
    O->>CT: GET /api/v1/products/{id} per item
    O->>O: validate products, split by seller,<br/>save order PENDING (saga STARTED)
    O->>I: reserve stock (reservationKey = order number)<br/>retry + circuit breaker

    alt reservation fails
        O->>I: release (compensation)
        O-->>C: CANCELLED, or COMPENSATION_PENDING if release unconfirmed
    else stock reserved
        O->>O: PENDING_PAYMENT (saga PAYMENT_PENDING)
        O->>P: POST /internal/v1/payments (X-Internal-Service-Key)
        O->>CA: DELETE /api/v1/cart (best effort)
        O-->>C: order PENDING_PAYMENT
    end

    Note over P: payment provider result (mock)
    P->>O: POST /api/v1/orders/internal/{id}/payment-result

    alt SUCCESS
        O->>I: commit reservation
        O->>O: CONFIRMED (saga COMPLETED)
        O-)MQ: notification.order.confirmed
    else FAILED
        O->>I: release reservation
        O->>O: PAYMENT_FAILED (saga FAILED)
        O-)MQ: notification.payment.failed
    else UNKNOWN
        Note over O,I: stock is kept, never released on an unknown result
    end

    MQ-)N: consume, idempotent via processed_events
```

## 4. Order and saga states

```mermaid
stateDiagram-v2
    direction TB
    [*] --> PENDING: order created (saga STARTED)

    PENDING --> PENDING_PAYMENT: stock reserved
    PENDING --> CANCELLED: reservation failed, stock released
    PENDING --> PENDING: release unconfirmed (saga COMPENSATION_PENDING)

    PENDING_PAYMENT --> CONFIRMED: payment SUCCESS, stock committed
    PENDING_PAYMENT --> PAYMENT_FAILED: payment FAILED, stock released
    PENDING_PAYMENT --> PENDING_PAYMENT: payment UNKNOWN, stock kept

    CONFIRMED --> [*]
    CANCELLED --> [*]
    PAYMENT_FAILED --> [*]

    note right of PENDING
        A scheduled reconciliation job retries the release
        for COMPENSATION_PENDING orders, then CANCELLED (saga FAILED)
    end note
```

## 5. Security model

```mermaid
flowchart LR
    c([Client])
    id["Identity Service<br/>issues HS256 JWT<br/>issuer: mousamart-identity"]
    gw["API Gateway<br/>validates JWT"]
    svc["Business services<br/>validate JWT again<br/>roles mapped to ROLE_*"]
    internal["Internal endpoints<br/>guarded by<br/>X-Internal-Service-Key"]

    c -->|"1. register / login"| id
    id -->|"2. access + refresh token"| c
    c -->|"3. Authorization: Bearer"| gw
    gw -->|"4. forward"| svc
    svc -->|"5. service-to-service"| internal
```

## 6. Design decisions

| Concern | Decision | Why |
|---|---|---|
| Data ownership | One MySQL database per service, no cross-service joins | Services can change their schema independently |
| Distributed transaction | Orchestrated saga in Order service with compensation (release reserved stock) | No 2PC across services, failures leave a recoverable state |
| Idempotency | `Idempotency-Key` header on checkout, stored on the order | A client retry never creates a second order or a second reservation |
| Inventory safety | Stock is reserved first, committed only after payment `SUCCESS`, released on `FAILED`, and never released on an `UNKNOWN` payment result | Prevents overselling and prevents releasing stock for a payment that may still succeed |
| Failed compensation | Order is kept as `PENDING` with saga `COMPENSATION_PENDING`; a scheduled reconciliation job retries the release | A temporary outage cannot leave stock reserved forever |
| Resilience | Retry and circuit breaker (Resilience4j) around inventory reservation, connect and read timeouts on REST clients | An unhealthy Inventory service fails fast instead of blocking checkout threads |
| Messaging | Topic exchange `mousamart.events`, routing key `notification.#`, durable queue with a dead-letter exchange and queue | Failed messages are parked instead of being lost or retried forever |
| Idempotent consumer | Notification service records handled events in `processed_events` | Redelivered messages do not create duplicate notifications |
| Configuration | Config Server (native profile) serving `config-repo`; values like hosts and URLs are overridable by environment variables | Same configuration runs locally and in Docker |
| Secrets | JWT secret (Base64, at least 256 bits) and the internal service key come from environment variables, never from the repository | `.env` is git-ignored, `.env.example` documents the variables |
| Containers | Multi-stage Dockerfile per module, non-root user, healthchecks through Actuator, startup order enforced with `depends_on: service_healthy` | Small images and a deterministic startup |
| CI | GitHub Actions matrix: build and test each module in parallel, then build Docker images, push to GHCR from `main` | Every change is verified, images are published automatically |
| Testing | Each service has a Spring context test that runs against real MySQL (and RabbitMQ) using Testcontainers, with the production schema scripts and `ddl-auto: validate` | Proves that entities match the real schema |

## 7. Known trade-offs

- The saga is orchestrated over synchronous REST. It is simple to follow and debug, but the Order service
  depends on the availability of the services it calls. An outbox-based event-driven saga would remove that coupling.
- RabbitMQ is used for notifications only, so event publishing is best effort and not transactional with the order update.
- Some internal endpoints are reachable through the gateway because they live under `/api/v1/...`
  (for example `/api/v1/orders/internal/**` and `/api/v1/inventory/internal/**`).
  They are protected by the `X-Internal-Service-Key` check, but blocking `**/internal/**` at the gateway would add a second layer.
- All services currently connect to MySQL with the same account. Separate database users per service would be the next hardening step.
