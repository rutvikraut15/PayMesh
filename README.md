# PayMesh — Distributed Payment Processing Engine

> **Simulation Notice:** PayMesh is a portfolio-grade simulated distributed payment processing engine. It **never** connects to real banks, payment gateways, or processes actual money.

PayMesh demonstrates enterprise Java backend engineering paired with a modern dark-first fintech operations console inspired by Stripe, Mercury, Ramp, Linear, and Vercel.

## Core Architecture & Engineering Highlights

- **Modular Monolith (Java 21 + Spring Boot 3.4)**: Clean separation across `auth`, `user`, `customer`, `account`, `payment`, `idempotency`, `ledger`, `refund`, `retry`, `reconciliation`, `audit`, `events`, and `dashboard`.
- **Payment Lifecycle State Machine**: Enforces valid transitions across `CREATED`, `PROCESSING`, `AUTHORIZED`, `CAPTURED`, `FAILED`, `CANCELLED`, `REFUND_PENDING`, `PARTIALLY_REFUNDED`, and `REFUNDED`.
- **SHA-256 Idempotency Engine**: Replaying the same idempotency key with the same payload returns the original transaction (`X-Idempotent-Replay: true`). Reusing the key with a different payload returns `409 Conflict`.
- **Immutable Double-Entry Ledger**: Every capture and refund reversal atomically posts strictly balanced `DEBIT` and `CREDIT` entries with unique posting keys preventing duplicates. Monetary values use `BigDecimal(19, 4)`.
- **Optimistic Locking & Transactions**: `@Version` optimistic locking and `@Transactional` boundaries safeguard account balances and concurrent mutations.
- **Full & Partial Refund Engine**: Validates refund eligibility, prevents over-refunds, supports idempotent refund requests, and posts compensating ledger entries.
- **Retry & Exponential Backoff**: Distinguishes retryable transient failures (`GATEWAY_TIMEOUT`) from permanent declines (`INSUFFICIENT_FUNDS`, `DO_NOT_HONOR`) with persisted `nextRetryAt` schedules.
- **Automated Reconciliation**: Audits payments and refunds against double-entry ledger postings to surface missing entries, unbalanced records, amount mismatches, or status discrepancies.
- **Transactional Outbox (Kafka-ready)**: Payment events are written atomically inside the database transaction and dispatched by a background publisher (with optional Kafka & Redis enablement in Docker).
- **JWT + RBAC Security**: BCrypt hashing, sliding-window rate limiting, and role-based permissions (`ADMIN`, `DEVELOPER`, `FINANCE`, `VIEWER`).

## Quick Start (Local Dev Profile — Zero External Dependencies)

The `dev` profile runs locally using H2 in PostgreSQL compatibility mode with an in-memory rate limiter and simulation outbox publisher.

### 1. Start Backend
```bash
cd backend
mvn spring-boot:run
```
- API Base URL: `http://localhost:8080/api`
- Swagger / OpenAPI UI: `http://localhost:8080/swagger-ui.html`

### 2. Start Frontend
```bash
cd frontend
npm install
npm run dev
```
- Web App: `http://localhost:5173`

### 3. Demo Simulation Credentials
| Role | Email | Password |
| :--- | :--- | :--- |
| **ADMIN** | `admin@paymesh.dev` | `Admin@PayMesh2026!` |
| **FINANCE** | `finance@paymesh.dev` | `Finance@2026!` |
| **DEVELOPER** | `dev@paymesh.dev` | `Developer@2026!` |
| **VIEWER** | `viewer@paymesh.dev` | `Viewer@2026!` |

## Production-Style Docker Compose (PostgreSQL + Redis + Kafka)

```bash
cp .env.example .env
docker compose up --build
```

## Automated Tests

```bash
cd backend
mvn test
```

Includes unit tests for the payment state machine and a full end-to-end Spring Boot integration test covering registration, customer/account creation, idempotent payment capture, replay and payload conflict detection, partial & full refunds, over-refund prevention, double-entry ledger balance invariants, transient failure retry recovery, and zero-discrepancy reconciliation.
