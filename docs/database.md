# Database Design

Each service owns a private MySQL schema (**database per service**). There are **10 databases** on one MySQL 8.4 server in the
Docker setup, but no service reads another service's database and there are **no foreign keys across databases**.
References between services are stored as plain ids and checked through the owning service's API.

The diagrams below are generated from the JPA entities. The Testcontainers tests start a real MySQL with the schema scripts in
`docker/mysql-init` and run Hibernate with `ddl-auto: validate`, so every entity column is checked against the real schema.

Conventions: money is `DECIMAL(19,2)`, timestamps are `DATETIME`, enums are stored as strings, `PK` primary key, `FK` foreign key inside the same database,
`UK` unique column.

## Logical references between databases

Dashed arrows are ids copied from another service (no database constraint).

```mermaid
flowchart LR
    identity[("identity_db")]
    user[("user_db")]
    seller[("seller_db")]
    catalog[("catalog_db")]
    inventory[("inventory_db")]
    cart[("cart_db")]
    order[("order_db")]
    payment[("payment_db")]
    notification[("notification_db")]
    review[("review_db")]
    cart -.->|"product_id"| catalog
    cart -.->|"account_id"| identity
    catalog -.->|"seller_id"| seller
    inventory -.->|"product_id"| catalog
    notification -.->|"account_id"| identity
    order -.->|"product_id"| catalog
    order -.->|"account_id"| identity
    order -.->|"seller_id"| seller
    payment -.->|"account_id"| identity
    payment -.->|"order_id"| order
    review -.->|"product_id"| catalog
    review -.->|"account_id"| identity
    review -.->|"order_id, order_item_id"| order
    seller -.->|"account_id"| identity
    user -.->|"account_id"| identity
```

## Schemas

### identity_db

Accounts, credentials, roles and refresh tokens (token rotation with families).

```mermaid
erDiagram
    roles {
        bigint id PK
        varchar(50) name UK
        varchar(255) description
    }
    accounts {
        bigint id PK
        varchar(255) email UK
        varchar(255) password_hash
        boolean enabled
        boolean email_verified
        datetime created_at
        datetime updated_at
    }
    refresh_tokens {
        bigint id PK
        bigint account_id FK
        varchar(255) token_hash UK
        varchar(100) token_family
        datetime expires_at
        datetime revoked_at
        bigint replaced_by_token_id
        datetime created_at
    }
    account_roles {
        bigint account_id PK, FK
        bigint role_id PK, FK
    }
    accounts ||--o{ refresh_tokens : "account_id"
    accounts ||--o{ account_roles : "account_id"
    roles ||--o{ account_roles : "role_id"
```

### user_db

Customer profiles and saved addresses.

```mermaid
erDiagram
    user_profiles {
        bigint id PK
        bigint account_id UK "-> identity_db.accounts (no FK, other service)"
        varchar(100) first_name
        varchar(100) last_name
        varchar(30) phone
        datetime created_at
        datetime updated_at
    }
    user_addresses {
        bigint id PK
        bigint profile_id FK
        varchar(50) label
        varchar(150) recipient_name
        varchar(30) phone
        varchar(255) address_line1
        varchar(255) address_line2
        varchar(100) city
        varchar(100) state
        varchar(30) postal_code
        varchar(100) country
        boolean default_address
        datetime created_at
        datetime updated_at
    }
    user_profiles ||--o{ user_addresses : "profile_id"
```

### seller_db

Seller applications, store details and approval status.

```mermaid
erDiagram
    sellers {
        bigint id PK
        bigint account_id UK "-> identity_db.accounts (no FK, other service)"
        varchar(150) store_name
        text description
        varchar(255) contact_email
        varchar(30) phone
        varchar(30) status
        varchar(1000) rejection_reason
        datetime created_at
        datetime updated_at
    }
```

| Table | Type | Name | Columns |
|---|---|---|---|
| sellers | INDEX | idx_sellers_status | status |

### catalog_db

Categories, products and product images.

```mermaid
erDiagram
    products {
        bigint id PK
        bigint seller_id "-> seller_db.sellers (no FK, other service)"
        bigint category_id FK
        varchar(200) name
        varchar(220) slug UK
        varchar(100) sku
        text description
        decimal(19,2) price
        varchar(3) currency
        varchar(30) status
        datetime created_at
        datetime updated_at
    }
    categories {
        bigint id PK
        varchar(150) name
        varchar(150) slug UK
        varchar(500) description
        bigint parent_id FK
        boolean active
        datetime created_at
        datetime updated_at
    }
    product_images {
        bigint id PK
        bigint product_id FK
        varchar(1000) image_url
        boolean is_primary
        int display_order
        datetime created_at
    }
    categories ||--o{ products : "category_id"
    categories |o--o{ categories : "parent_id"
    products ||--o{ product_images : "product_id"
```

### inventory_db

Stock levels, stock movements and the reservations used by the checkout saga.

```mermaid
erDiagram
    stock_movements {
        bigint id PK
        bigint product_id "-> catalog_db.products (no FK, other service)"
        varchar(30) movement_type
        int quantity
        varchar(100) reference_key
        varchar(255) reason
        datetime created_at
    }
    stock_reservations {
        bigint id PK
        varchar(100) reservation_key UK
        varchar(20) status
        datetime created_at
        datetime updated_at
    }
    stock_reservation_items {
        bigint id PK
        bigint reservation_id FK
        bigint product_id "-> catalog_db.products (no FK, other service)"
        int quantity
    }
    inventory {
        bigint id PK
        bigint product_id UK "-> catalog_db.products (no FK, other service)"
        int available_quantity
        int reserved_quantity
        datetime created_at
        datetime updated_at
    }
    stock_reservations ||--o{ stock_reservation_items : "reservation_id"
```

### cart_db

One cart per account with its items.

```mermaid
erDiagram
    cart_items {
        bigint id PK
        bigint cart_id FK
        bigint product_id "-> catalog_db.products (no FK, other service)"
        int quantity
        datetime created_at
        datetime updated_at
    }
    carts {
        bigint id PK
        varchar(100) account_id "-> identity_db.accounts (no FK, other service)"
        datetime created_at
        datetime updated_at
    }
    carts ||--o{ cart_items : "cart_id"
```

| Table | Type | Name | Columns |
|---|---|---|---|
| cart_items | UNIQUE | uk_cart_product | cart_id, product_id |
| carts | UNIQUE | uk_cart_account | account_id |

### order_db

Orders split per seller, order items, status history and saga state.

```mermaid
erDiagram
    orders {
        bigint id PK
        varchar(255) account_id "-> identity_db.accounts (no FK, other service)"
        varchar(255) order_number UK
        varchar(255) idempotency_key UK
        decimal(19,2) subtotal
        decimal(19,2) shipping_fee
        decimal(19,2) discount
        decimal(19,2) total_amount
        varchar(3) currency
        varchar(255) status
        json shipping_address_snapshot
        varchar(255) saga_status
        varchar(255) current_step
        varchar(255) reservation_key
        varchar(500) failure_reason
        datetime created_at
        datetime updated_at
    }
    order_status_history {
        bigint id PK
        bigint order_id FK
        varchar(255) old_status
        varchar(255) new_status
        varchar(255) reason
        datetime changed_at
    }
    seller_orders {
        bigint id PK
        bigint order_id FK
        bigint seller_id "-> seller_db.sellers (no FK, other service)"
        varchar(255) status
        decimal(19,2) shipping_fee
        datetime created_at
    }
    order_items {
        bigint id PK
        bigint seller_order_id FK
        bigint product_id "-> catalog_db.products (no FK, other service)"
        varchar(255) product_name
        varchar(255) sku
        decimal(19,2) unit_price
        int quantity
        decimal(19,2) line_total
        varchar(255) status
    }
    orders ||--o{ order_status_history : "order_id"
    orders ||--o{ seller_orders : "order_id"
    seller_orders ||--o{ order_items : "seller_order_id"
```

| Table | Type | Name | Columns |
|---|---|---|---|
| seller_orders | UNIQUE | uk_order_seller | order_id, seller_id |

### payment_db

One payment per order with its payment attempts.

```mermaid
erDiagram
    payments {
        bigint id PK
        bigint order_id UK "-> order_db.orders (no FK, other service)"
        varchar(255) account_id "-> identity_db.accounts (no FK, other service)"
        decimal(19,2) amount
        varchar(3) currency
        varchar(255) status
        varchar(255) provider
        datetime created_at
        datetime updated_at
    }
    payment_attempts {
        bigint id PK
        bigint payment_id FK
        int attempt_number
        varchar(255) provider
        varchar(255) provider_reference
        decimal(19,2) amount
        varchar(3) currency
        varchar(255) status
        varchar(500) failure_reason
        varchar(255) idempotency_key UK
        datetime created_at
        datetime updated_at
    }
    payments ||--o{ payment_attempts : "payment_id"
```

| Table | Type | Name | Columns |
|---|---|---|---|
| payment_attempts | UNIQUE | uk_payment_attempt_number | payment_id, attempt_number |

### notification_db

In-app notifications, delivery records per channel and processed event ids (idempotent consumer).

```mermaid
erDiagram
    notifications {
        bigint id PK
        varchar(100) event_id UK
        varchar(100) account_id "-> identity_db.accounts (no FK, other service)"
        varchar(50) event_type
        varchar(200) title
        varchar(1000) message
        bigint reference_id
        boolean is_read
        datetime created_at
        datetime read_at
    }
    notification_deliveries {
        bigint id PK
        bigint notification_id FK
        varchar(30) channel
        varchar(255) recipient
        varchar(30) status
        int attempt_count
        varchar(500) failure_reason
        datetime created_at
        datetime sent_at
    }
    processed_events {
        varchar(100) event_id PK
        varchar(50) event_type
        datetime processed_at
    }
    notifications ||--o{ notification_deliveries : "notification_id"
```

| Table | Type | Name | Columns |
|---|---|---|---|
| notification_deliveries | UNIQUE | uk_notification_channel | notification_id, channel |

### review_db

Product reviews with moderation status.

```mermaid
erDiagram
    reviews {
        bigint id PK
        varchar(100) account_id "-> identity_db.accounts (no FK, other service)"
        bigint order_id "-> order_db.orders (no FK, other service)"
        bigint order_item_id "-> order_db.order_items (no FK, other service)"
        bigint product_id "-> catalog_db.products (no FK, other service)"
        varchar(200) product_name
        varchar(100) sku
        int rating
        varchar(2000) comment
        varchar(30) status
        datetime created_at
        datetime updated_at
    }
```

| Table | Type | Name | Columns |
|---|---|---|---|
| reviews | UNIQUE | uk_review_account_order_item | account_id, order_item_id |
| reviews | INDEX | idx_reviews_product_status | product_id, status |
| reviews | INDEX | idx_reviews_account | account_id |


## Design notes

- **Account ids are stored with different types.** `identity_db`, `user_db` and `seller_db` use `BIGINT`, while `cart_db`, `order_db`,
  `payment_db`, `notification_db` and `review_db` store `account_id` as `VARCHAR` (the value comes from the JWT subject claim).
  It works because the id is only ever copied and compared, but using one type everywhere would be cleaner.
- **Order data is a snapshot.** `order_items` keeps `product_name`, `sku` and `unit_price`, and `orders.shipping_address_snapshot` is a JSON copy,
  so an order never changes when the catalog or the user's address book changes.
- **Idempotency is enforced by the database.** `orders.idempotency_key`, `payment_attempts.idempotency_key` and
  `notifications.event_id` are unique, and `processed_events` records the events already handled.
- **Stock reservations are keyed by order number.** `stock_reservations.reservation_key` is the order number, so commit and release calls are safe to repeat.
