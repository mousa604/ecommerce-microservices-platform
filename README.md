# MousaMart

[![CI](https://github.com/mousa604/ecommerce-microservices-platform/actions/workflows/ci.yml/badge.svg)](https://github.com/mousa604/ecommerce-microservices-platform/actions/workflows/ci.yml)
![Java](https://img.shields.io/badge/Java-21-orange)
![Spring Boot](https://img.shields.io/badge/Spring%20Boot-4.2-6DB33F)
![Docker](https://img.shields.io/badge/Docker-Compose-2496ED)

An e-commerce backend built as **13 Spring Boot microservices**. It covers the full buying flow: registration and JWT login, catalog, stock, cart, a checkout saga with payment and compensation, and asynchronous notifications through RabbitMQ.

Everything starts with one command: `docker compose up -d`.

## Highlights

- **Checkout saga (orchestration over REST)** in the order service: reserve stock, create the payment, then confirm or compensate. A scheduled reconciliation job retries failed stock releases, and stock is never released when the payment result is unknown.
- **Idempotent checkout.** The `Idempotency-Key` header is required, so a client retry returns the original order instead of creating a duplicate.
- **Resilience4j** retry and circuit breaker around the inventory reservation call, plus connect and read timeouts on REST clients.
- **Event-driven notifications.** Order events go to a RabbitMQ topic exchange with a dead-letter queue. The notification service consumes them idempotently through a `processed_events` table.
- **Database per service** (MySQL 8.4), with schemas validated against the JPA entities by Testcontainers tests (`ddl-auto: validate`).
- **Security.** The API Gateway validates JWT access tokens (HS256) and each service is also a resource server with role-based access (`CUSTOMER`, `SELLER`, `ADMIN`). Service-to-service endpoints require an `X-Internal-Service-Key` header, compared in constant time.
- **Centralised configuration** with Spring Cloud Config and service discovery with Eureka. Every secret comes from environment variables and none is committed.
- **CI.** GitHub Actions builds and tests all 13 modules with Testcontainers and builds all 13 Docker images. On `main` the images are pushed to GHCR.

## Architecture

```mermaid
flowchart LR
    client([Client]) --> gw["API Gateway :8080<br/>JWT · routing · CORS"]
    gw --> svc["10 business services"]
    svc -. registers .-> eureka["Eureka :8761"]
    svc -. config .-> cfg["Config Server :8888"]
    svc --> db[("MySQL<br/>database per service")]
    svc -- "order events" --> mq{{"RabbitMQ"}}
    mq --> notif["Notification service"]
```

| Layer | Modules |
|---|---|
| Edge | API Gateway `8080` |
| Platform | Config Server `8888`, Discovery Server `8761` |
| Business | Identity `8081`, Catalog `8082`, Inventory `8083`, Cart `8084`, Order `8085`, Payment `8086`, Notification `8087`, Review `8088`, Seller `8089`, User `8090` |
| Data and messaging | MySQL 8.4, RabbitMQ 3.13 |

More diagrams (service dependencies, checkout sequence, order state machine, security flow) are in **[docs/architecture.md](docs/architecture.md)**. The database diagrams are in **[docs/database.md](docs/database.md)**.

## Tech stack

Java 21 · Spring Boot 4.2 · Spring Cloud 2026.0 (Gateway, Config, Eureka, LoadBalancer) · Spring Security (OAuth2 resource server, JWT) · Spring Data JPA / Hibernate · MySQL 8.4 · RabbitMQ · Resilience4j · springdoc-openapi · Docker / Docker Compose · GitHub Actions · JUnit 5 + Testcontainers

## Getting started

### Prerequisites

- Docker Desktop (give it at least **6 GB** of memory: 15 containers run together)
- Git. Java and Maven are only needed if you want to run tests outside Docker.

### 1. Configure secrets

```bash
cp .env.example .env
```

Open `.env` and fill the values. The JWT secret must be **Base64 of at least 32 random bytes**:

```bash
openssl rand -base64 32        # use the output as MOUSAMART_JWT_SECRET
openssl rand -hex 24           # use the output as MOUSAMART_INTERNAL_SERVICE_KEY
```

### 2. Run everything

```bash
docker compose up -d --build
docker compose ps              # wait until every container is healthy (about 2-3 minutes)
```

Containers start in dependency order: MySQL and RabbitMQ, then Config Server, Discovery Server, API Gateway, and finally the services. Only the gateway publishes a port to your machine.

| URL | What |
|---|---|
| http://localhost:8080 | API Gateway (all API calls) |
| http://localhost:8080/swagger-ui.html | Swagger UI with all 10 services |
| http://localhost:8761 | Eureka dashboard |
| http://localhost:15672 | RabbitMQ management UI |

### 3. Try it

```bash
# register and log in
curl -s -X POST http://localhost:8080/api/v1/auth/register \
  -H "Content-Type: application/json" \
  -d '{"email":"demo@mousamart.test","password":"Password123!"}'

curl -s -X POST http://localhost:8080/api/v1/auth/login \
  -H "Content-Type: application/json" \
  -d '{"email":"demo@mousamart.test","password":"Password123!"}'
```

For the whole flow (catalog, stock, cart, checkout) import the Postman collection described below.

### Stop

```bash
docker compose down            # keep the data
docker compose down -v         # also delete the MySQL volume
```

## API documentation

- **Swagger UI:** `http://localhost:8080/swagger-ui.html`. Use **Authorize** with an access token from the login response.
- **Postman:** import [`docs/postman/MousaMart.postman_collection.json`](docs/postman/MousaMart.postman_collection.json) and [`docs/postman/MousaMart-local.postman_environment.json`](docs/postman/MousaMart-local.postman_environment.json). Login stores the tokens and each request saves the ids that the next one needs.

### Endpoint overview

| Service | Base path | Examples |
|---|---|---|
| Identity | `/api/v1/auth` | register, login, refresh, logout |
| User | `/api/v1/users` | profile, addresses |
| Seller | `/api/v1/sellers` | seller applications, store profile, admin approval |
| Catalog | `/api/v1/products`, `/api/v1/categories` | search, CRUD, status |
| Inventory | `/api/v1/inventory` | stock, adjustments |
| Cart | `/api/v1/cart` | add, update, remove, clear |
| Order | `/api/v1/orders` | `POST /checkout`, order history |
| Payment | `/api/v1/payments` | payment of an order |
| Notification | `/api/v1/notifications` | list, unread count, mark as read |
| Review | `/api/v1/reviews` | create, list, moderation |

## The checkout flow

```mermaid
sequenceDiagram
    participant C as Client
    participant O as Order service
    participant K as Cart
    participant I as Inventory
    participant P as Payment
    participant Q as RabbitMQ
    C->>O: POST /checkout (Idempotency-Key)
    O->>K: read cart
    O->>I: reserve stock (retry + circuit breaker)
    O->>P: create payment
    P-->>O: payment result
    alt success
        O->>I: commit reservation
        O->>Q: ORDER_CONFIRMED
    else failure
        O->>I: release reservation (compensation)
        O->>Q: PAYMENT_FAILED
    end
```

The detailed sequence and the state machine are in [docs/architecture.md](docs/architecture.md).

## Testing

Each service has a Spring context test that runs against a **real MySQL container** (and RabbitMQ for order and notification) using Testcontainers. The schema comes from `docker/mysql-init/*.sql`, the same scripts Docker Compose uses, so a mismatch between an entity and a table fails the build. Docker must be running.

```bash
cd services/order-service
./mvnw verify
```

## CI/CD

[`.github/workflows/ci.yml`](.github/workflows/ci.yml) runs on pushes to `main` and `phase-*` branches and on pull requests:

1. **build-and-test:** a matrix of 13 modules running `mvn verify`.
2. **docker:** builds the 13 Docker images (multi-stage, JRE 21, non-root user). On `main` they are pushed to GitHub Container Registry.

## Project structure

```
MousaMart/
├── infrastructure/
│   ├── api-gateway/
│   ├── config-server/
│   └── discovery-server/
├── services/
│   ├── identity-service/   user-service/      seller-service/
│   ├── catalog-service/    inventory-service/ cart-service/
│   └── order-service/      payment-service/   notification-service/   review-service/
├── config-repo/            # per-service configuration served by Config Server
├── docker/mysql-init/      # one schema script per database
├── docs/                   # architecture, database diagrams, Postman collection
├── docker-compose.yml
└── .env.example
```

## Design decisions and trade-offs

The full list is in [docs/architecture.md](docs/architecture.md). The main ones:

- **Orchestrated saga over REST** instead of choreography, so the checkout logic stays in one place and is easy to follow and test. The cost is that the order service depends on the other services being up, which is why the inventory call has retry and a circuit breaker.
- **RabbitMQ only for notifications.** Checkout needs a synchronous answer, so events are used where eventual consistency is fine.
- **Mock payment provider.** There is no real payment gateway; the payment service simulates provider results.
- **Known limitations:** internal endpoints are protected by a shared key and are reachable through the gateway route patterns, and the services share one MySQL account. Blocking `/internal/**` at the gateway and using one database user per service are the next hardening steps.

## Roadmap

- [ ] Block `/internal/**` at the gateway and use a separate database user per service
- [ ] Cloud deployment (the images are already built and pushed by CI)
- [ ] Distributed tracing and metrics (Micrometer, Prometheus, Grafana)
- [ ] Unit and integration tests for the business logic beyond the context tests

## Author

**Mohamed Mousa**, Java backend developer. [GitHub](https://github.com/mousa604)
