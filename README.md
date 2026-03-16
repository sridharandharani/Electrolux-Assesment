# Country-Based Product API

Kotlin/Ktor service for managing products, country-specific VAT, and concurrency-safe discount application backed by PostgreSQL.

## Requirements

- Java 17
- Docker and Docker Compose for the containerized path
- Optional: local Gradle installation if you want to run without Docker

## Run with Docker Compose

```bash
docker compose up --build
```

The API will be available at `http://localhost:8080`.

## Run locally with Gradle

1. Start PostgreSQL:

```bash
docker compose up postgres -d
```

2. Run the application:

```bash
gradle run
```

Environment variables are optional because the defaults already point at the Docker Compose database:

- `JDBC_URL`
- `DB_USER`
- `DB_PASSWORD`
- `PORT`

## Run tests

```bash
gradle test
```

Tests require a running PostgreSQL instance (same defaults). Override via `TEST_JDBC_URL`, `TEST_DB_USER`, `TEST_DB_PASSWORD` if your local DB differs.

## Seed data

The service seeds these products on startup if they do not already exist:

- `p-100` / `Nordic Chair` / Sweden / `120.0`
- `p-101` / `Berlin Lamp` / Germany / `80.0`
- `p-102` / `Paris Desk` / France / `150.0`
- `p-103` / `Stockholm Shelf` / Sweden / `95.0`

## API examples

Get all Swedish products:

```bash
curl "http://localhost:8080/products?country=Sweden"
```

Apply a discount:

```bash
curl -X PUT "http://localhost:8080/products/p-100/discount" \
  -H "Content-Type: application/json" \
  -d '{
    "discountId": "launch-sale",
    "percent": 10
  }'
```

If the discount is applied for the first time, the API returns `201 Created`. If the same discount has already been applied to that product, the API returns `200 OK` and does not mutate state again.
