# LedgerPay

**Payment Orchestration & Ledger Engine**

A production-style payment gateway backend built with Spring Boot. It is modeled on how platforms such as Razorpay and Stripe move money safely under concurrent load.

`Java 21` · `Spring Boot 4` · `PostgreSQL` · `Spring Security` · `Resilience4j` · `Testcontainers` · `Docker`

## Contents

- [The Problem](#the-problem)
- [Engineering Highlights](#engineering-highlights)
- [Architecture](#architecture)
- [Tech Stack](#tech-stack)
- [Getting Started](#getting-started)
- [Testing](#testing)
- [API Documentation](#api-documentation)
- [Project Structure](#project-structure)
- [Roadmap](#roadmap)

## The Problem

Moving money over an API is deceptively hard:

- Networks retry requests.
- Several requests can hit the same balance at the same instant.
- A failed webhook notification must not undo a successful payment.

LedgerPay is built to solve these problems correctly, going well beyond CRUD endpoints over a `payments` table.

## Engineering Highlights

| Concern | Solution |
|---|---|
| **Duplicate requests** | Idempotency is enforced by an application-level fast-path check and a database unique constraint with graceful conflict recovery, so a retried request cannot create a duplicate charge. |
| **Accounting integrity** | Every payment creates a balanced debit and credit pair in a double-entry ledger, verifiable independently of the wallet balance. |
| **Concurrent balance updates** | Pessimistic locking (`SELECT ... FOR UPDATE`) protects wallet balances. |
| **Webhook delivery** | Asynchronous, HMAC-signed delivery with exponential backoff. A circuit breaker fails fast once a merchant endpoint is confirmed down. |
| **Authentication** | Long-lived API keys for merchant server-to-server calls and short-lived JWTs for internal admin operations, matching each caller's risk profile. |
| **Test fidelity** | Tests run against real PostgreSQL through Testcontainers, because constraint and locking behaviour is not reliably reproduced by in-memory databases. |

### Design decision: pessimistic over optimistic locking

Optimistic locking was implemented first and tested with 10 simultaneous requests against the same wallet. It proved insufficient under that contention. After comparing both approaches with real data, it was replaced with pessimistic locking.

## Architecture

```
Merchant ── API key ──┐
                      ├──▶  LedgerPay API ──▶  PostgreSQL (payments, wallets, ledger)
Admin ───── JWT ──────┘          │
                                 └── async, HMAC-signed ──▶  Merchant webhook
```

## Tech Stack

| Area | Technology |
|---|---|
| Language and framework | Java 21, Spring Boot 4 |
| Data | PostgreSQL, Spring Data JPA |
| Security | Spring Security, JWT |
| Resilience and rate limiting | Resilience4j, Bucket4j |
| Testing | JUnit 5, Mockito, MockMvc, Testcontainers |
| Tooling | Maven, Docker |

## Getting Started

### Prerequisites

- JDK 21
- Maven
- PostgreSQL
- Docker (for Testcontainers-based tests)

### Run locally

1. Create the database:

   ```sql
   CREATE DATABASE payflow_db;
   ```

2. Add your local PostgreSQL credentials to `src/main/resources/application.yml`.
3. Start the application:

   ```bash
   mvn spring-boot:run
   ```

The API is available at `http://localhost:8080`.

### Configuration

Default credentials and secrets are for local development only. In production, set these environment variables:

| Variable | Purpose |
|---|---|
| `PAYFLOW_JWT_SECRET` | Secret used to sign JWTs |
| `PAYFLOW_ADMIN_USERNAME` | Admin username |
| `PAYFLOW_ADMIN_PASSWORD` | Admin password |

## Testing

```bash
mvn test
```

The suite includes unit tests (Mockito), integration tests against PostgreSQL (Testcontainers) and security-layer tests (MockMvc).

## API Documentation

- **Swagger UI:** `http://localhost:8080/swagger-ui.html` (while the application is running)
- **Postman collection:** `docs/payflow-postman-collection.json`

## Project Structure

```
src/main/java/com/niteshmishra/payflow/
├── controller/    # REST endpoints
├── service/       # Business logic
├── repository/    # Data access (Spring Data JPA)
├── entity/        # JPA domain models
├── dto/           # API request and response shapes
├── mapper/        # Entity and DTO conversion
├── exception/     # Centralized error handling
└── config/        # Security, async, rate limiting, resilience
```

