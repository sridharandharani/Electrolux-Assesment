# Architecture

## Overview

The service is a single Ktor application with three main parts:

- HTTP layer: validates requests and returns JSON responses.
- Repository layer: uses PostgreSQL through JDBC/HikariCP.
- Pricing model: computes `finalPrice = basePrice × (1 - totalDiscount%) × (1 + VAT%)`.

## Data model

- `products`
  - `id` primary key
  - `name`
  - `base_price`
  - `country`
- `product_discounts`
  - `product_id` foreign key to `products`
  - `discount_id`
  - `percent`
  - `created_at`
  - primary key `(product_id, discount_id)`

## Concurrency approach

Concurrency safety is enforced by PostgreSQL, not in-memory locking.

- The `product_discounts` table has a unique key on `(product_id, discount_id)`.
- `PUT /products/{id}/discount` uses `INSERT ... ON CONFLICT DO NOTHING`.
- Under concurrent requests for the same discount and product:
  - one transaction inserts the row and returns `201 Created`
  - all later conflicting transactions become no-ops and return `200 OK`
- This guarantees idempotency and prevents duplicate discount persistence even under concurrent load.

## Sequence diagrams

### GET /products

```mermaid
sequenceDiagram
    participant Client
    participant Ktor as Ktor API
    participant Repo as ProductRepository
    participant DB as PostgreSQL

    Client->>Ktor: GET /products?country=Sweden
    Ktor->>Ktor: Validate country
    Ktor->>Repo: findProductsByCountry("Sweden")
    Repo->>DB: SELECT products by country
    DB-->>Repo: Product rows
    Repo->>DB: SELECT discounts for returned products
    DB-->>Repo: Discount rows
    Repo-->>Ktor: Products with discounts
    Ktor->>Ktor: Compute finalPrice with VAT
    Ktor-->>Client: 200 OK + products JSON
```

### PUT /products/{id}/discount

```mermaid
sequenceDiagram
    participant Client
    participant Ktor as Ktor API
    participant Repo as ProductRepository
    participant DB as PostgreSQL

    Client->>Ktor: PUT /products/p-100/discount
    Ktor->>Ktor: Validate payload
    Ktor->>Repo: applyDiscount(productId, discount)
    Repo->>DB: SELECT product by id
    DB-->>Repo: Product row
    Repo->>DB: INSERT discount ON CONFLICT DO NOTHING
    alt First request wins
        DB-->>Repo: 1 row inserted
        Repo->>DB: SELECT product + discounts
        DB-->>Repo: Updated state
        Repo-->>Ktor: Applied
        Ktor-->>Client: 201 Created
    else Duplicate concurrent request
        DB-->>Repo: 0 rows inserted
        Repo->>DB: SELECT product + discounts
        DB-->>Repo: Existing state
        Repo-->>Ktor: AlreadyApplied
        Ktor-->>Client: 200 OK
    end
```
