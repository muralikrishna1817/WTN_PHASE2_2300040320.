# Library Management System — Capstone Project

A full-stack, microservices-based **Library Management System** built with **React (Vite + Bootstrap 5)** and **Spring Boot 3.4 / Spring Cloud 2024.0**, featuring **real-time cross-tab UI synchronization**, **Netflix Eureka** service discovery, **Spring Cloud Gateway**, **OpenFeign + Resilience4j** circuit breakers, **stateless JWT RBAC**, and **MySQL 8.4** with strict database-per-service isolation.

---

## Table of Contents
1. [Architecture Overview](#1-architecture-overview)
2. [Technology Stack](#2-technology-stack)
3. [Key Features & Business Rules](#3-key-features--business-rules)
4. [Project Structure](#4-project-structure)
5. [Quick Start (Docker Compose)](#5-quick-start-docker-compose)
6. [Service URLs & Database Viewer (Adminer)](#6-service-urls--database-viewer-adminer)
7. [Seeded Test Credentials](#7-seeded-test-credentials)
8. [Local Development & Automated Tests](#8-local-development--automated-tests)
9. [ER Diagrams (Per-Service Schemas)](#9-er-diagrams-per-service-schemas)
10. [API Reference](#10-api-reference)
11. [End-to-End Verification & Postman](#11-end-to-end-verification--postman)
12. [Submission Screenshot Checklist](#12-submission-screenshot-checklist)

---

## 1. Architecture Overview

```mermaid
flowchart TD
  UI["React 18 SPA (Nginx :80 / Vite :5173)"] --> GW["API Gateway (:8080)"]
  GW -. "Service Discovery" .-> EU["Eureka Discovery Server (:8761)"]
  GW --> A["auth-service (:8081)"]
  GW --> B["book-service (:8082)"]
  GW --> BR["borrow-service (:8083)"]
  GW --> F["fine-service (:8084)"]
  GW --> N["notification-service (:8085)"]

  BR -->|"Feign + Circuit Breaker (/internal/**)"| A
  BR -->|"Feign + Circuit Breaker (/internal/**)"| B
  BR -->|"Feign + Circuit Breaker (/internal/**)"| F
  BR -->|"Feign + Circuit Breaker (/internal/**)"| N

  A --> DB1[("MySQL: auth_db")]
  B --> DB2[("MySQL: book_db")]
  BR --> DB3[("MySQL: borrow_db")]
  F --> DB4[("MySQL: fine_db")]
  N --> DB5[("MySQL: notification_db")]

  ADM["Adminer Web DB UI (:8088)"] --> DB1
  ADM --> DB2
  ADM --> DB3
  ADM --> DB4
  ADM --> DB5
```

---

## 2. Technology Stack

| Layer | Technologies & Pinned Versions |
|---|---|
| **Backend Core** | Java 17 LTS, Spring Boot `3.4.3`, Spring Cloud `2024.0.1` (Moorgate), Maven |
| **Microservices** | Netflix Eureka Discovery, Spring Cloud Gateway (WebFlux), OpenFeign, Resilience4j |
| **Security** | Spring Security, Stateless JWT (`jjwt 0.12.6`), BCrypt, `X-Service-Token` for `/internal/**` |
| **Persistence** | Spring Data JPA / Hibernate, MySQL `8.4` (5 isolated schemas & users), H2 (test profile) |
| **API Docs** | `springdoc-openapi` `2.8.5` (Swagger UI per service) |
| **Frontend** | React `18.3`, Vite `6.x`, React Router `7.x`, Axios, Bootstrap `5.3`, BroadcastChannel Live Sync |
| **Testing** | JUnit 5, Mockito, Spring MockMvc / WebTestClient, Vitest, React Testing Library |
| **DevOps** | Docker Compose, Multi-stage Dockerfiles, Nginx `1.27`, Adminer |

---

## 3. Key Features & Business Rules

### Real-Time User Experience
- **Live Sync Engine:** Polls active views every 5 seconds when visible, refreshes on focus, and broadcasts state mutations across open browser tabs via `BroadcastChannel` (changes made by a Librarian appear live in a Member's open tab).
- **Live Alerts & Countdowns:** Stackable toast notifications (`aria-live="polite"`), due-date and `READY` pickup hold countdowns, Grid/Table catalogue switcher, debounced live search, light/dark theme toggle, and 1-click demo credential quick-fill on login.

### Enforced Backend Business Rules (Configurable via `.env`)
| Rule | Env Variable | Default |
|---|---|---|
| Maximum active + pending loans per member | `LIBRARY_MAX_ACTIVE_LOANS` | `3` |
| Loan period and renewal extension | `LIBRARY_LOAN_PERIOD_DAYS` | `14` days |
| Maximum renewals per loan (only if not overdue & no `WAITING` queue) | `LIBRARY_MAX_RENEWALS` | `1` |
| Hold duration for `READY` reservations | `LIBRARY_RESERVATION_HOLD_DAYS` | `2` days |
| Overdue fine rate | `LIBRARY_FINE_PER_DAY` | `Rs 5.00` / day |
| Unpaid fine threshold blocking new loans | `LIBRARY_MAX_UNPAID_FINE` | `Rs 100.00` |

### Concurrency & Resilience Guarantees
- **Zero Negative Stock:** `book-service` uses an atomic conditional SQL update (`WHERE available_copies > 0 AND active = true`) and idempotent `stock_holds` keyed by `stock_ref`.
- **Per-Member Pessimistic Locking:** `borrow-service` locks the member's `member_locks` row (`SELECT ... FOR UPDATE`) before validating loan limits.
- **Fault Tolerance & Recovery:** Saves loans as `PENDING` before calling `book-service`, retries deferred holds/releases/fines via `LoanSyncScheduler`, refuses new loans (`503`) if `auth-service` or `fine-service` is down, and isolates notification outages via Resilience4j fallback.

---

## 4. Project Structure

```text
LibraryManagement/
├── backend/
│   ├── pom.xml                  # Multi-module Maven parent POM
│   ├── Dockerfile               # Parameterized multi-stage Maven + JRE 17 build
│   ├── discovery-server/        # Eureka server (:8761)
│   ├── api-gateway/             # Gateway routing, CORS, edge JWT validation (:8080)
│   ├── auth-service/            # Users, roles, JWT issuance, member/staff admin (:8081)
│   ├── book-service/            # Catalogue, authors, categories, stock holds (:8082)
│   ├── borrow-service/          # Loans, renewals, reservations, Feign + Resilience4j (:8083)
│   ├── fine-service/            # Overdue fines, payment simulation, fine reports (:8084)
│   └── notification-service/    # Persistent + logged member notices (:8085)
├── frontend/
│   ├── Dockerfile               # Multi-stage Vite build + Nginx 1.27
│   ├── nginx.conf               # SPA routing + /api/** proxy to api-gateway:8080
│   └── src/
│       ├── api/                 # Axios client, 401 expiry interceptor, endpoint wrappers
│       ├── components/          # AppShell, Icons, PaginationBar, StateBlocks, StatusBadge
│       ├── context/             # AuthContext, LiveSyncContext, ToastContext
│       ├── pages/               # Role-based pages (Dashboard, Catalogue, Issue/Return, etc.)
│       ├── routes/              # ProtectedRoute (auth + RBAC)
│       ├── utils/               # Countdown & formatting helpers
│       └── __tests__/           # Vitest + React Testing Library tests
├── infra/mysql/init.sql         # Creates 5 isolated schemas and scoped DB users
├── postman/                     # 13-request E2E Postman collection
├── docker-compose.yml           # Full stack (MySQL, 7 services, Frontend, Adminer)
├── .env.example                 # Environment & business-rule configuration template
└── README.md                    # Project documentation
```

---

## 5. Quick Start (Docker Compose)

### Prerequisites
- **Docker Desktop** running (no local Java, Maven, Node.js, or MySQL required when running via Docker).
- Free host ports: `80`, `3306`, `8080`–`8085`, `8088`, `8761`. *(If local MySQL already uses `3306`, stop it or change `"3306:3306"` to `"3307:3306"` in `docker-compose.yml`.)*

### Start Everything in One Command
```powershell
docker compose up --build
```
*(Works out of the box with local development defaults. To customize secrets or rules, copy `.env.example` to `.env`, replace the `<...>` placeholders, and update matching DB passwords in [infra/mysql/init.sql](infra/mysql/init.sql) before the first `docker compose up`.)*

Wait ~30–60 seconds after containers start for all microservices to finish healthchecks and Eureka registration.

### Stop / Reset
```powershell
# Stop containers (preserves MySQL data)
docker compose down

# Stop containers and reset database volumes (re-seeds fresh demo data on next start)
docker compose down -v
```

---

## 6. Service URLs & Database Viewer (Adminer)

| Component | URL | Notes |
|---|---|---|
| **React Frontend UI** | http://localhost | Nginx serving React SPA + `/api` proxy |
| **API Gateway** | http://localhost:8080 | Single entry point for REST APIs |
| **Eureka Dashboard** | http://localhost:8761 | Shows all registered microservices |
| **Adminer (Web DB UI)** | http://localhost:8088 | System: `MySQL`, Server: `mysql`, User: `root`, Password: `root_dev_password_change_me` |
| **Swagger UI (Auth)** | http://localhost:8081/swagger-ui.html | OpenAPI docs (`8082` Book, `8083` Borrow, `8084` Fine, `8085` Notification) |

---

## 7. Seeded Test Credentials

`auth-service` seeds **1 Admin, 1 Librarian, and 3 Members**, and `book-service` seeds **20 books** across 6 categories and 17 authors automatically on startup:

| Role | Name | Email | Password |
|---|---|---|---|
| `ADMIN` | Library Admin | `admin@library.com` | `Admin@123` |
| `LIBRARIAN` | Head Librarian | `librarian@library.com` | `Librarian@123` |
| `MEMBER` | Alice Johnson | `alice@library.com` | `Member@123` |
| `MEMBER` | Bob Williams | `bob@library.com` | `Member@123` |
| `MEMBER` | Charlie Patel | `charlie@library.com` | `Member@123` |

---

## 8. Local Development & Automated Tests

*(Requires JDK 17+, Maven 3.9+, and Node.js 20+.)*

- **Backend Suite (38 JUnit 5 / MockMvc / Concurrency tests using H2 MySQL-mode):**
  ```powershell
  cd backend
  mvn test
  ```
- **Frontend Suite (4 Vitest + React Testing Library tests + production bundle check):**
  ```powershell
  cd frontend
  npm install
  npm test
  npm run build
  ```

---

## 9. ER Diagrams (Per-Service Schemas)

Cross-service references (`member_id`, `book_id`, `loan_id`) are stored as plain scalar values—there are **no cross-database foreign keys**.

### `auth_db` (`auth-service`)
```mermaid
erDiagram
    USERS {
        bigint id PK
        varchar name
        varchar email UK
        varchar password_hash
        varchar role "ADMIN | LIBRARIAN | MEMBER"
        boolean active
        datetime created_at
        datetime updated_at
    }
```

### `book_db` (`book-service`)
```mermaid
erDiagram
    CATEGORIES ||--o{ BOOKS : classifies
    BOOKS }o--o{ AUTHORS : written_by
    CATEGORIES {
        bigint id PK
        varchar name UK
    }
    AUTHORS {
        bigint id PK
        varchar name UK
    }
    BOOKS {
        bigint id PK
        varchar isbn UK
        varchar title
        varchar description
        int published_year
        int total_copies
        int available_copies
        boolean active
        bigint category_id FK
        datetime created_at
        datetime updated_at
    }
    STOCK_HOLDS {
        bigint id PK
        varchar stock_ref UK
        bigint book_id
        varchar status "HELD | RELEASED"
        datetime created_at
        datetime released_at
    }
```

### `borrow_db` (`borrow-service`)
```mermaid
erDiagram
    LOANS {
        bigint id PK
        bigint member_id
        bigint book_id
        varchar member_name
        varchar member_email
        varchar book_title
        varchar stock_ref UK
        date issued_at
        date due_date
        date returned_at
        int renew_count
        varchar status "PENDING | ACTIVE | RETURNED | FAILED"
        boolean fine_synced
        boolean stock_synced
        datetime created_at
    }
    RESERVATIONS {
        bigint id PK
        bigint member_id
        bigint book_id
        varchar member_email
        varchar book_title
        varchar stock_ref
        varchar status "WAITING | READY | FULFILLED | CANCELLED | EXPIRED"
        datetime created_at
        datetime expires_at
    }
    MEMBER_LOCKS {
        bigint id PK
        bigint member_id UK
    }
```

### `fine_db` (`fine-service`)
```mermaid
erDiagram
    FINES {
        bigint id PK
        bigint loan_id UK
        bigint member_id
        varchar member_email
        varchar book_title
        int overdue_days
        decimal amount
        varchar status "UNPAID | PAID"
        datetime created_at
        datetime paid_at
        varchar payment_reference
    }
```

### `notification_db` (`notification-service`)
```mermaid
erDiagram
    NOTIFICATIONS {
        bigint id PK
        bigint member_id
        varchar type
        varchar message
        varchar event_key UK
        datetime created_at
        boolean is_read
    }
```

---

## 10. API Reference

All client requests enter through `http://localhost:8080/api/**`. Errors follow `{ "timestamp", "status", "code", "message", "path" }`.

| Service | Method & Path | Access | Purpose |
|---|---|---|---|
| **Auth** | `POST /api/auth/register` | Public | Register new `MEMBER` account |
| **Auth** | `POST /api/auth/login` | Public | Authenticate & receive JWT |
| **Auth** | `GET /api/users/me`, `PUT /api/users/me` | `MEMBER`, `LIBRARIAN`, `ADMIN` | View/update own profile |
| **Auth** | `GET /api/members`, `PATCH /api/members/{id}/status` | `LIBRARIAN`, `ADMIN` | Search & toggle member accounts |
| **Auth** | `POST /api/librarians`, `GET /api/librarians`, `PATCH /api/librarians/{id}/status` | `ADMIN` | Manage librarian staff |
| **Book** | `GET /api/books`, `GET /api/books/{id}`, `GET /api/categories`, `GET /api/authors` | `MEMBER`, `LIBRARIAN`, `ADMIN` | Paginated search, filters & details |
| **Book** | `POST /api/books`, `PUT /api/books/{id}`, `DELETE /api/books/{id}` | `LIBRARIAN`, `ADMIN` | Create, edit & soft-delete books |
| **Book** | `POST /api/categories`, `POST /api/authors` | `LIBRARIAN`, `ADMIN` | Create categories & authors |
| **Borrow** | `POST /api/loans`, `POST /api/loans/{id}/return` | `LIBRARIAN` | Issue & return books |
| **Borrow** | `POST /api/loans/{id}/renew` | `MEMBER` (own), `LIBRARIAN` | Renew active non-overdue loan once |
| **Borrow** | `GET /api/loans/my` | `MEMBER` | Member's own loan history |
| **Borrow** | `GET /api/loans`, `POST /api/loans/{id}/simulate-overdue` | `LIBRARIAN`, `ADMIN` | All loans + overdue demo helper |
| **Borrow** | `POST /api/reservations`, `DELETE /api/reservations/{id}`, `GET /api/reservations/my` | `MEMBER` (own) | Reserve when `availableCopies == 0` |
| **Borrow** | `GET /api/reservations` | `LIBRARIAN`, `ADMIN` | All reservations |
| **Fine** | `GET /api/fines/my`, `GET /api/fines/my/unpaid-total` | `MEMBER` | Member's own fines & balance |
| **Fine** | `GET /api/fines` | `LIBRARIAN`, `ADMIN` | All fines |
| **Fine** | `POST /api/fines/{id}/pay` | `LIBRARIAN` | Mark fine `PAID` (simulated ref) |
| **Notify** | `GET /api/notifications/my`, `PATCH /api/notifications/{id}/read` | `MEMBER` (own) | In-app notifications |
| **Reports** | `GET /api/reports/loans`, `GET /api/reports/fines` | `ADMIN`, `LIBRARIAN` | Live circulation & fine analytics |

> **Security Note:** `/internal/**` endpoints are rejected by the API Gateway (`403 FORBIDDEN`) and protected on downstream services with `X-Service-Token`.

---

## 11. End-to-End Verification & Postman

Import [postman/LibraryManagement.postman_collection.json](postman/LibraryManagement.postman_collection.json) into Postman and run it against `http://localhost:8080` to verify the complete lifecycle:
1. Register Member & Login
2. Search Catalogue (`Clean`)
3. Librarian Issues Book (`ACTIVE`)
4. Simulate 4 Days Overdue & Return Book (`RETURNED`, Rs 20.00 fine created, notifications persisted)
5. Member Views Fines & Notifications
6. Librarian Marks Fine `PAID` (`SIM-...`)
7. Admin Views Loan & Fine Reports + RBAC `403` verification

---

## 12. Submission Screenshot Checklist

- [ ] **Eureka Dashboard** (`http://localhost:8761`) showing all services `UP`
- [ ] **Split-Screen Login & Registration** with validation & demo quick-fill
- [ ] **Real-Time Member Dashboard & Book Catalogue** (Grid & Table views, live stock progress bars)
- [ ] **Librarian Circulation Desk** issuing a book and simulating overdue
- [ ] **Cross-Tab Real-Time Sync** showing instant Member toast alert & updated fine/notification badges
- [ ] **Librarian Collecting Fine Payment** (`PAID` with `SIM-` receipt reference)
- [ ] **Admin Analytics Reports** (Loan distribution & fine recovery charts)
- [ ] **Adminer Database View** (`http://localhost:8088`) showing isolated schemas (`auth_db`, `book_db`, `borrow_db`, `fine_db`, `notification_db`)
- [ ] **Postman Collection Run** (all 13 requests passing) & automated `mvn test` / `npm test` output
