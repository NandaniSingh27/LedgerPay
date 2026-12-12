# PayFlow — Payment Orchestration & Ledger Engine

A production-style payment gateway backend built with Spring Boot, modeled on how real payment platforms like Razorpay and Stripe handle money movement safely under concurrent load.

## The Problem

Moving money over an API is deceptively hard. Networks retry requests. Multiple requests can hit the same account balance at the same instant. A webhook notification failing shouldn't be able to undo a payment that already succeeded. PayFlow is built specifically to solve these problems correctly — not just to expose CRUD endpoints over a `payments` table.

## Key Engineering Highlights

- **Idempotent payments** — protected at both the application layer (fast-path check) and the database layer (unique constraint + graceful conflict recovery), so a retried request can never create a duplicate charge.
- **Double-entry ledger accounting** — every payment produces a balanced debit/credit pair, verifiable independently of the wallet balance, the same principle real accounting systems use.
- **Concurrency-safe balance updates** — empirically tested under 10 simultaneous requests against the same wallet. Optimistic locking was tried first, measured under real contention, and found insufficient at this load — replaced with pessimistic locking (`SELECT ... FOR UPDATE`) after comparing both with real data.
- **Decoupled, resilient webhook delivery** — async, HMAC-signed, retried with exponential backoff, and protected by a circuit breaker that fails fast once a merchant endpoint is confirmed down — rather than repeatedly wasting time on a dead server.
- **Dual authentication model** — long-lived API keys for merchant server-to-server calls, short-lived JWTs for internal admin operations, reflecting the different risk profiles of each caller type.
- **Tested against real Postgres**, not H2 — via Testcontainers — because the correctness guarantees above depend on real database constraint and locking behavior that in-memory databases don't reliably replicate.

## Architecture

```mermaid
flowchart TB
    Client([Merchant / Admin Client])

    subgraph Security["Security Layer"]
        ApiKeyFilter["API Key Filter<br/>(Merchants)"]
        JwtFilter["JWT Filter<br/>(Admins)"]
        RateLimit["Rate Limiter<br/>(Bucket4j, per-merchant)"]
    end

    Controller["Controller Layer<br/>(PaymentController, AdminController)"]
    Service["PaymentService<br/>(idempotency · ledger · locking)"]

    subgraph Data["Data Layer"]
        DB[(PostgreSQL)]
    end

    subgraph Async["Async Webhook Delivery"]
        EventListener["TransactionalEventListener<br/>(AFTER_COMMIT)"]
        WebhookService["WebhookDeliveryService<br/>(HMAC-signed, Circuit Breaker)"]
        Retry["Retry Scheduler<br/>(exponential backoff)"]
    end

    Merchant([Merchant's Server])

    Client --> ApiKeyFilter
    Client --> JwtFilter
    ApiKeyFilter --> RateLimit
    RateLimit --> Controller
    JwtFilter --> Controller
    Controller --> Service
    Service <--> DB
    Service -.publishes event.-> EventListener
    EventListener --> WebhookService
    WebhookService --> Merchant
    Retry --> WebhookService
```

## Tech Stack

Java 21 · Spring Boot 4 · Spring Data JPA · Spring Security · PostgreSQL · Resilience4j · Bucket4j · JWT · Testcontainers · JUnit 5 / Mockito · Docker

## API Documentation

- **Interactive Swagger UI:** `http://localhost:8080/swagger-ui.html` (once running)
- **Postman Collection:** [`docs/payflow-postman-collection.json`](./docs/payflow-postman-collection.json)

## Getting Started
> **Note:** Default credentials/secrets above are for local development only.
> In production, set `PAYFLOW_JWT_SECRET`, `PAYFLOW_ADMIN_USERNAME`, and
> `PAYFLOW_ADMIN_PASSWORD` as environment variables.

### Prerequisites
- JDK 21
- Maven
- PostgreSQL (or Docker, for Testcontainers-based tests)

### Running locally

1. Create the database:
```sql
   CREATE DATABASE payflow_db;
```
2. Configure `src/main/resources/application.yml` with your local Postgres credentials.
3. Run:
```bash
   mvn spring-boot:run
```
4. The API is available at `http://localhost:8080`.

## Testing

```bash
mvn test
```

Includes unit tests (Mockito), integration tests against a real Postgres instance via Testcontainers, and security-layer tests via MockMvc.

## Project Structure

src/main/java/com/niteshmishra/payflow/
├── controller/ REST endpoints
├── service/ Business logic
├── repository/ Data access (Spring Data JPA)
├── entity/ JPA-mapped domain models
├── dto/ API request/response shapes
├── mapper/ Entity ↔ DTO conversion
├── exception/ Centralized error handling
└── config/ Security, async, rate limiting, resilience config

## What I'd Add Next

- Shared rate-limit state across multiple instances (currently per-instance, would move to Redis for horizontal scaling)
- Merchant self-service onboarding (currently seeded manually)
- Correlation ID propagation across async thread boundaries (currently scoped to the originating request thread only)