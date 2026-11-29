# Banking System

[![CI](https://github.com/hassenkhrouf/banking-system/actions/workflows/ci.yml/badge.svg)](https://github.com/hassenkhrouf/banking-system/actions/workflows/ci.yml)
![Angular](https://img.shields.io/badge/Angular-21-DD0031?logo=angular&logoColor=white)
![Spring Boot](https://img.shields.io/badge/Spring_Boot-3.5-6DB33F?logo=springboot&logoColor=white)
![Java](https://img.shields.io/badge/Java-21-ED8B00?logo=openjdk&logoColor=white)
![PostgreSQL](https://img.shields.io/badge/PostgreSQL-16-4169E1?logo=postgresql&logoColor=white)
![License](https://img.shields.io/badge/License-MIT-green)

A full-stack banking application with JWT authentication, account management, deposits,
withdrawals, transfers and transaction history. Built as a real client/server split:
an Angular SPA talking to a Spring Boot REST API backed by PostgreSQL.

- **Frontend:** https://banking-system-weld.vercel.app
- **API:** https://banking-system-api-7aag.onrender.com
- **Demo note:** the API runs on Render's free tier, so the first request can take
  ~30 seconds while the instance wakes up.

![Sign in](docs/screenshots/login.jpeg)

## Architecture

```mermaid
flowchart LR
  A[Angular 21 SPA<br/>Vercel] -->|HTTPS + JWT| B[Spring Boot 3.5<br/>REST API]
  B -->|JPA / Hibernate| C[(PostgreSQL 16)]
  B --> D[Spring Security<br/>JWT filter]
  B --> E[Service layer<br/>transactions]
```

The backend is stateless: every request carries a JWT, Spring Security validates it, and
the service layer enforces ownership and account state before any balance changes.

## Tech stack

| Layer | Technology |
| --- | --- |
| Frontend | Angular 21, TypeScript, RxJS, GSAP, AOS |
| Backend | Spring Boot 3.5, Spring Security, Spring Data JPA |
| Database | PostgreSQL 16 |
| Auth | JWT access + refresh tokens |
| Tests | JUnit 5, Mockito, AssertJ (backend) · Vitest (frontend) |
| CI | GitHub Actions: Maven tests + Angular build and tests |
| Deployment | Vercel (frontend), Render (API + database) |

## Features

### Customer

- Register and sign in with JWT authentication
- Create savings or current accounts
- Deposit, withdraw and transfer funds
- View account details and transaction history
- Real-time balance updates in the dashboard

### Admin

- User overview and account management
- Enable or disable users
- Inspect all accounts and transactions

### UI

- Responsive glass-morphism design
- Loading states and animated transitions
- Form validation with inline errors
- Toast notifications

## Tests

```bash
# Backend — 29 tests
cd backend && mvn test

# Frontend — 9 tests
cd frontend && npm run test:ci
```

The backend suite uses Mockito to test the money paths without a database:

| Suite | What it protects |
| --- | --- |
| `TransactionServiceImplTest` | Deposits, withdrawals, transfers, insufficient funds, inactive accounts, ownership, admin access, history |
| `AccountServiceImplTest` | Account creation, number collisions, access rules, closing rules |
| `BankingApplicationTests` | Spring context and configuration |

The frontend suite uses Angular's HTTP testing backend:

| Suite | What it protects |
| --- | --- |
| `auth.service.spec` | Login/register requests, token storage, logout, role checks |
| `account.service.spec` | Account list, detail, creation and closing requests |
| `app.component.spec` | Application bootstrap |

## Engineering decisions

- **Money is `BigDecimal`, never `double`.** Every balance and amount is a
  `BigDecimal` with scale 2, and comparisons use `compareTo`.
- **Authorization is server-side.** The UI hides actions, but the API re-checks that the
  caller owns the account (admins are the only exception, and only for deposits).
- **Balance changes are atomic.** Deposit, withdraw and transfer run inside
  `@Transactional`, so a failure cannot leave one side of a transfer updated.
- **State is explicit.** Accounts are `ACTIVE`, `FROZEN` or `CLOSED`; transfers require
  both sides to be active and closing requires a zero balance.
- **CI is the contract.** Lint/build/tests run on every push; the badge is the real
  workflow, not a decoration.

## Local setup

### Prerequisites

- Java 21+, Maven 3.9+
- Node.js 20+, npm 10+
- PostgreSQL 16+ (or Docker)

### Database

```bash
docker compose up -d
```

Or create a local database named `banking_db`.

### Backend

```bash
cd backend
mvn spring-boot:run
```

Runs at `http://localhost:8080`.

### Frontend

```bash
cd frontend
npm install
npm start
```

Runs at `http://localhost:4200`.

## Environment variables

Create `.env` in the project root (see `.env.example`):

| Variable | Default | Description |
| --- | --- | --- |
| `DB_URL` | `jdbc:postgresql://localhost:5432/banking_db` | Database URL |
| `DB_USERNAME` | `postgres` | Database user |
| `DB_PASSWORD` | `postgres` | Database password |
| `JWT_SECRET` | auto-generated | JWT signing secret |
| `JWT_EXPIRATION_MS` | `900000` | Access token expiry (15 min) |
| `JWT_REFRESH_EXPIRATION_MS` | `604800000` | Refresh token expiry (7 days) |
| `CORS_ALLOWED_ORIGINS` | `http://localhost:4200` | Allowed CORS origins |

## API

### Auth

| Method | Path | Description |
| --- | --- | --- |
| POST | `/api/auth/register` | Register a user |
| POST | `/api/auth/login` | Sign in |
| POST | `/api/auth/refresh` | Refresh the access token |
| GET | `/api/auth/profile` | Current user |

### Accounts

| Method | Path | Description |
| --- | --- | --- |
| GET | `/api/accounts/my` | Accounts of the current user |
| POST | `/api/accounts` | Create an account |
| GET | `/api/accounts/{number}` | Account details |
| PATCH | `/api/accounts/{number}/close` | Close an empty account |

### Transactions

| Method | Path | Description |
| --- | --- | --- |
| POST | `/api/transactions/deposit` | Deposit funds |
| POST | `/api/transactions/withdraw` | Withdraw funds |
| POST | `/api/transactions/transfer` | Transfer funds |
| GET | `/api/transactions/{number}` | Transaction history |

### Admin

| Method | Path | Description |
| --- | --- | --- |
| GET | `/api/admin/users` | List users |
| PATCH | `/api/admin/users/{id}/toggle-enabled` | Enable or disable a user |
| GET | `/api/admin/accounts` | List all accounts |
| GET | `/api/admin/transactions` | List all transactions |

## Project structure

```text
banking-system/
  backend/            Spring Boot API
    src/main/java/    controllers, services, repositories, security
    src/test/java/    unit tests
  frontend/           Angular application
    src/app/          components, services, guards, models
  database/           SQL schema
  docker-compose.yml  local PostgreSQL
  vercel.json         monorepo deployment config
```

## License

[MIT](LICENSE)
