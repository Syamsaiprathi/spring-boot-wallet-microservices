# Digital Wallet Microservices Platform

A distributed digital wallet and ledger system built with **Java 17+**, **Spring Boot**, **Gradle**, **PostgreSQL**, **Flyway**, and **Docker**. Designed around production fintech patterns—including **database-enforced idempotency**, **immutable double-entry ledger accounting**, **optimistic locking**, and **Saga compensating rollbacks**—to guarantee financial consistency across independent microservices.

---

## System Architecture

### Currently Implemented Services
| Service | Port | Database | Responsibilities |
| :--- | :--- | :--- | :--- |
| **`wallet-service`** | `8081` | PostgreSQL (`wallet_db`, port `5432`) | Wallet creation, balance queries, atomic credit & debit operations |
| **`transaction-service`** | `8082` | PostgreSQL (`transaction_db`, port `5436`) | Transfer orchestration, `Idempotency-Key` enforcement, immutable double-entry ledger, Saga rollbacks |

### Planned Platform Services
| Service | Responsibilities |
| :--- | :--- |
| **API Gateway** | Single entry point, routing, rate limiting, and JWT validation |
| **User & Auth Service** | User registration, login, KYC metadata, and JWT token issuance |
| **Notification Service** | Asynchronous email/SMS/push alerts consumed via Kafka or RabbitMQ |
| **Payment Gateway Service** *(Optional)* | External top-up and withdrawal simulation |

---

## Key Distributed Systems Patterns

*   **Database-Enforced Idempotency:** Every `POST /api/v1/transactions/transfer` requires an `Idempotency-Key` header backed by a `UNIQUE` database constraint. Replaying a `COMPLETED` or `FAILED` key returns the cached result without re-executing; concurrent `PENDING` requests return `409 Conflict`.
*   **Saga Pattern (Compensating Transactions):** If debiting the source wallet succeeds but crediting the destination wallet fails, `transaction-service` automatically issues a compensating credit back to the source wallet and records the transaction as `FAILED`.
*   **Immutable Double-Entry Ledger:** Completed transfers write two immutable rows (`DEBIT` and `CREDIT`) to `ledger_entries` using `NUMERIC(19, 4)` precision. Completed ledger records are never mutated; reversals are recorded as new offsetting entries.
*   **Optimistic Locking & Schema Migrations:** Entities use `@Version` to prevent lost updates under concurrent writes, and all schema changes are version-controlled with **Flyway**.
*   **Declarative Inter-Service Communication:** `transaction-service` communicates with `wallet-service` via Spring's `RestClient` and `@HttpExchange` (`WalletServiceClient`).

---

## Tech Stack

*   **Core:** Java 17+, Spring Boot 3.x+, Spring Data JPA, Spring Web (`RestClient` / `@HttpExchange`)
*   **Build Tool:** Gradle
*   **Databases & Caching:** PostgreSQL 17 (`postgres:17-alpine`), Flyway, Redis 7 (`redis:7-alpine`, planned for caching/rate-limiting)
*   **Messaging & Observability (Planned):** Apache Kafka / RabbitMQ, Micrometer, Prometheus, Grafana
*   **Infrastructure & CI/CD:** Docker, Docker Compose (with `messaging` and `apps` profiles), GitHub Actions
*   **Testing:** JUnit 5, Mockito, Spring Boot Test

---

## Project Roadmap & Milestones

- [x] **Milestone 1: `wallet-service`** — Wallet CRUD, credit/debit endpoints, PostgreSQL containerization, Flyway migrations, optimistic locking
- [x] **Milestone 2: `transaction-service`** — Cross-service transfers, `Idempotency-Key` enforcement, immutable double-entry ledger, Saga compensating rollbacks, Mockito unit tests
- [ ] **Milestone 3: API Gateway & User/Auth Service** — Centralized routing, JWT authentication, and Redis-backed rate limiting
- [ ] **Milestone 4: Event-Driven Notifications & Observability** — Kafka/RabbitMQ integration, `notification-service`, metrics, and GitHub Actions CI

---

## Getting Started

### Prerequisites
*   Java 17+
*   Docker Desktop
*   Git

### 1. Start Infrastructure Containers
From the repository root:
```powershell
# Start core databases (PostgreSQL)
docker compose up -d

# Optional: include messaging or containerized app profiles when configured
# docker compose --profile messaging up -d
# docker compose --profile apps up -d
