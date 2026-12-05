# Digital Wallet Platform

A distributed, microservices-based digital wallet system built with **Java**, **Spring Boot**, **PostgreSQL**, and **Docker**. Designed for strict financial consistency, idempotent peer-to-peer (P2P) transfers, and fault-tolerant transaction processing.

![Java](https://img.shields.io/badge/Java-25%2B-ED8B00?style=flat&logo=openjdk&logoColor=white)
![Spring Boot](https://img.shields.io/badge/Spring%20Boot-3.x-6DB33F?style=flat&logo=springboot&logoColor=white)
![PostgreSQL](https://img.shields.io/badge/PostgreSQL-17-4169E1?style=flat&logo=postgresql&logoColor=white)
![Docker](https://img.shields.io/badge/Docker-Compose-2496ED?style=flat&logo=docker&logoColor=white)
![Gradle](https://img.shields.io/badge/Build-Gradle-02303A?style=flat&logo=gradle&logoColor=white)

---

## Architecture

Each microservice owns its domain logic and dedicated database schema, communicating synchronously via REST for critical financial state changes and asynchronously via an event broker for downstream side effects.

```mermaid
flowchart LR
    Client[Web / Mobile Client] --> GW[API Gateway]
    GW --> Auth[User & Auth Service]
    GW --> Wallet[Wallet Service]
    GW --> Tx[Transaction / Ledger Service]

    Tx -- RestClient / Idempotency-Key --> Wallet
    Wallet --> WDB[(PostgreSQL - Wallet DB)]
    Tx --> TDB[(PostgreSQL - Ledger DB)]
    Auth --> ADB[(PostgreSQL - Auth DB)]

    Tx -. Transaction Events .-> MQ[[Kafka / RabbitMQ]]
    MQ --> Notif[Notification Service]
```

### Microservices Overview

| Service | Responsibility |
| :--- | :--- |
| **API Gateway** | Single entry point handling routing, CORS, rate limiting, and JWT validation. |
| **User & Auth Service** | User registration, BCrypt password hashing, RBAC, and JWT/refresh token management. |
| **Wallet Service** | Wallet lifecycle, multi-currency balance tracking, credit/debit operations, and account freezing. |
| **Transaction Service** | P2P transfer orchestration, idempotency enforcement, and an immutable append-only ledger. |
| **Notification Service** | Event-driven email/SMS/push alerts for completed and failed transactions. |

---

## Key Features

### Core Functionalities
- **Wallet Management:** Create, query, freeze/unfreeze, and manage user wallets with strict overdraft prevention.
- **Peer-to-Peer (P2P) Transfers:** Atomic internal money movement between wallets with full auditability.
- **Immutable Ledger:** Append-only transaction history tracking every debit, credit, and transfer state transition.
- **Asynchronous Alerts:** Decoupled notifications triggered by transaction lifecycle events.

### Engineering & Distributed Systems
- **Idempotency Guarantees:** Database-backed `Idempotency-Key` validation prevents duplicate charges on client or network retries.
- **Concurrency Control:** Optimistic/pessimistic locking protects account balances against race conditions under concurrent requests.
- **Failure Recovery (Saga / Compensating Actions):** Automatic rollback and refund workflows if a transfer debits the sender but fails to credit the receiver.
- **Versioned Database Migrations:** Automated, reproducible schema evolution powered by Flyway.
- **Stateless Security:** JWT-based authentication and endpoint-level rate limiting.

---

## Tech Stack

- **Backend:** Java 25+, Spring Boot 3.x, Spring Data JPA, Spring Security, Spring Cloud Gateway
- **Inter-Service Communication:** Spring `RestClient` / `@HttpExchange`, Apache Kafka (or RabbitMQ)
- **Database & Caching:** PostgreSQL, Flyway, Redis
- **Infrastructure & Build:** Docker, Docker Compose, Gradle, GitHub Actions
- **Observability & Docs:** Spring Boot Actuator, OpenAPI / Swagger UI, Prometheus, Grafana

---

## Repository Structure

```text
digital-wallet-platform/
├── api-gateway/
├── auth-service/
├── wallet-service/
├── transaction-service/
├── notification-service/
├── docker-compose.yml
└── README.md
```

---

## Getting Started

### Prerequisites
- **Java 25+**
- **Docker & Docker Compose**
- **Gradle** (or use the included `./gradlew` wrapper)

### 1. Clone the Repository
```bash
git clone [https://github.com/](https://github.com/)<your-username>/digital-wallet-platform.git
cd digital-wallet-platform
```

### 2. Start Infrastructure Services
Launch PostgreSQL and supporting containers using Docker Compose:
```bash
docker compose up -d
```

### 3. Run the Wallet Service
```bash
cd wallet-service
./gradlew bootRun
```
> **Windows (PowerShell):** Use `.\gradlew.bat bootRun` instead.

Flyway migrations will run automatically on startup and initialize the required database tables.

### 4. Verify the Service
Create a wallet and check its balance:
```bash
curl -X POST http://localhost:8081/api/v1/wallets \
  -H "Content-Type: application/json" \
  -d '{
    "userId": "550e8400-e29b-41d4-a716-446655440000",
    "currency": "INR"
  }'
```

---

## Development Roadmap

- [x] **Milestone 1:** Wallet Service (CRUD, PostgreSQL + Docker, Flyway migrations, credit/debit validation)
- [ ] **Milestone 2:** Transaction Service (Immutable ledger, `Idempotency-Key` deduplication, P2P transfers, compensating rollbacks)
- [ ] **Milestone 3:** User & Auth Service + API Gateway (JWT authentication, RBAC, rate limiting)
- [ ] **Milestone 4:** Event-Driven Notifications & Observability (Kafka/RabbitMQ, Prometheus/Grafana, OpenAPI docs)

---

## License

This project is licensed under the MIT License. See the [LICENSE](https://github.com/Syamsaiprathi/spring-boot-wallet-microservices.git) file for details.