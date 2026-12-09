# Spring Boot Wallet Microservices Platform

An event-driven banking and digital wallet microservices platform built with **Java 25**, **Spring Boot 4.2.0**, **PostgreSQL**, **Flyway**, **Apache Kafka (KRaft)**, and **Docker Compose**.

---

## Architecture Overview

| Service | Port | Database (Host Port) | Responsibility |
|---|---|---|---|
| `wallet-service` | `8081` | `wallet_db` (`5435`) | Wallet CRUD, balance management, atomic debit/credit, optimistic locking (`@Version`). |
| `transaction-service` | `8082` | `transaction_db` (`5436`) | Idempotent transfers (`Idempotency-Key`), immutable double-entry ledger (`NUMERIC(19,4)`), Saga compensating rollbacks, and Transactional Outbox publishing. |
| `notification-service` | `8083` | `notification_db` (`5437`) | Kafka consumer with DB-backed idempotent deduplication (`processed_events`), exponential backoff retries, and Dead Letter Topic (`wallet.transactions.DLT`) routing. |

### Shared Infrastructure (`compose.yaml`)

| Container | Host Port | Purpose |
|---|---|---|
| `wallet-postgres` | `5435` | PostgreSQL 17 (`wallet_db`) |
| `transaction-postgres` | `5436` | PostgreSQL 17 (`transaction_db`) |
| `notification-postgres` | `5437` | PostgreSQL 17 (`notification_db`) |
| `wallet-redis` | `6379` | Redis 7 cache/coordination |
| `wallet-kafka` | `9092` | Apache Kafka 3.9.1 (KRaft mode, 3 partitions) |
| `wallet-kafka-ui` | `8090` | Browser UI for inspecting topics, messages, and consumer lag |

---

## Completed Milestones

- [x] **Milestone 1 — Wallet Service:** REST API on port `8081`, containerized PostgreSQL, Flyway migrations, optimistic locking, and balance validation.
- [x] **Milestone 2 — Transaction & Ledger Service:** REST API on port `8082`, declarative HTTP client (`RestClient` / `@HttpExchange`), database-enforced `Idempotency-Key` protection, immutable ledger entries, and Saga compensating credits on failure.
- [x] **Milestone 3 — Event-Driven Messaging (Kafka + Outbox):**
  - Transactional Outbox (`outbox_events` table + `FOR UPDATE SKIP LOCKED` scheduled relay) in `transaction-service`.
  - Event-driven `notification-service` on port `8083` with `processed_events` (`ON CONFLICT DO NOTHING`) idempotent consumption.
  - Exponential backoff retries (`1s` -> `2s` -> `4s`) and automatic poison-pill routing to `wallet.transactions.DLT`.

---

## Local Setup & Running

### 1. Start Infrastructure
From the repository root:

```powershell
docker compose up -d
docker compose ps