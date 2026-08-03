# API Health & Observability Platform

A production-grade platform for monitoring microservice health endpoints. Teams register their services, the platform polls them on a configurable schedule, classifies results, aggregates metrics, sends threshold-based alerts, and generates downloadable reports — all exposed through a secured REST API and a Streamlit dashboard.

Built as a portfolio project demonstrating a broad set of backend engineering skills, then evolved into a fully multi-tenant product with real cloud integrations.

---

## Live Demo

| Service | URL |
|---------|-----|
| Streamlit Dashboard | https://api-monitoring-production-1dca.up.railway.app |
| REST API / Swagger | https://apimonitoringplatform-production.up.railway.app/swagger-ui.html |

**Default credentials:** `admin` / `admin123`

---

## Architecture

```mermaid
%%{init: {"theme": "neutral", "flowchart": {"curve": "basis", "htmlLabels": true}} }%%
flowchart TB
    subgraph CLIENTS["👤 Clients"]
        direction LR
        Browser["Web Browser"]
        API3["3rd-Party API Consumers"]
    end

    subgraph FRONTEND["🖥️ Frontend — Streamlit (Python)"]
        direction LR
        UI["Multipage App\nDashboard · Services · Health Checks\nAlerts · Reports · Users · Profile"]
        APIClient["api_client.py\nAuto 401 → refresh → retry"]
    end

    subgraph EDGE["🚪 Edge / Security"]
        direction LR
        JWTFilter["JWT Auth Filter\nSpring Security 6"]
        RBAC["Role Guard\nADMIN / VIEWER"]
    end

    subgraph BACKEND["⚙️ Spring Boot 3 Backend — Java 17"]
        direction TB
        subgraph MODULES["Domain Modules"]
            direction LR
            AuthM["auth\nlogin · refresh · reset · users"]
            ServiceM["service\nregistry · config (owner-scoped)"]
            EngineM["engine\nscheduler · WebClient polling"]
            MetricsM["metrics\naggregation · uptime · dashboard"]
            AlertM["alert\nrules · dedup · notify"]
            ReportM["report\nCSV gen · presigned URLs"]
        end
        Common["common\nexceptions · API envelope · MDC request tracing"]
    end

    subgraph SCHED["⏱️ Dynamic Polling Engine"]
        direction LR
        TaskSched["TaskScheduler\nper-service cron, no restart"]
        WebClient["Reactive WebClient\nnon-blocking fan-out"]
        Targets["Monitored Services\n(customer endpoints)"]
        TaskSched --> WebClient --> Targets
        Targets -. UP / DEGRADED / DOWN .-> WebClient
    end

    subgraph DATA["💾 Data Layer"]
        direction LR
        PG[("PostgreSQL 16\nFlyway V1–V9")]
        Redis[("Redis 7\nper-user dashboard cache")]
    end

    subgraph EXTERNAL["☁️ External Integrations"]
        direction LR
        Gmail["Gmail SMTP\nalerts · password reset"]
        R2["Cloudflare R2\nS3-compatible report storage"]
    end

    subgraph CICD["🔁 CI/CD — GitHub Actions"]
        direction LR
        Build["Build + 41 Tests\n(PG + Redis service containers)"]
        Image["Docker Image\nMulti-stage build"]
        Push["Push to Docker Hub"]
        Build --> Image --> Push
    end

    subgraph INFRA["🚀 Deployment Targets"]
        direction LR
        Railway["Railway (prod)\nmanaged Postgres + Redis\nauto-deploy on merge"]
        Compose["Docker Compose\nlocal / staging"]
        K8s["Kubernetes + Helm\napp · postgres · redis · streamlit"]
    end

    Browser --> UI
    API3 --> JWTFilter
    UI --> APIClient --> JWTFilter
    JWTFilter --> RBAC --> MODULES
    AuthM --> Common
    ServiceM --> Common
    EngineM --> Common
    MetricsM --> Common
    AlertM --> Common
    ReportM --> Common

    ServiceM -- "cron config" --> TaskSched
    EngineM --> TaskSched
    WebClient -- "persist results" --> PG
    MetricsM -- "read/aggregate" --> PG
    MetricsM -- "cache dashboard" --> Redis
    AuthM -- "users · refresh tokens" --> PG
    ServiceM -- "owner-scoped CRUD" --> PG
    AlertM -- "alert_logs" --> PG
    AlertM -- "send email" --> Gmail
    ReportM -- "upload CSV" --> R2
    ReportM -- "presigned URL" --> APIClient

    Push -.->|auto-deploy webhook| Railway
    Push -.-> Compose
    Push -.-> K8s

    classDef client fill:#e8eefc,stroke:#3b5bdb,stroke-width:1px,color:#1a2b6d;
    classDef frontend fill:#e6f7f0,stroke:#12876f,stroke-width:1px,color:#0b4d3f;
    classDef edge fill:#fdecea,stroke:#c92a2a,stroke-width:1px,color:#7d1a1a;
    classDef backend fill:#fff3d6,stroke:#e0982a,stroke-width:1px,color:#6b4a06;
    classDef sched fill:#f1e9fb,stroke:#7d4dc4,stroke-width:1px,color:#3d2266;
    classDef data fill:#e3f2fd,stroke:#1565c0,stroke-width:1px,color:#0b3866;
    classDef ext fill:#fbe9f0,stroke:#c2185b,stroke-width:1px,color:#6b0f36;
    classDef infra fill:#eceff1,stroke:#455a64,stroke-width:1px,color:#1c2b30;

    class Browser,API3 client;
    class UI,APIClient frontend;
    class JWTFilter,RBAC edge;
    class AuthM,ServiceM,EngineM,MetricsM,AlertM,ReportM,Common backend;
    class TaskSched,WebClient,Targets sched;
    class PG,Redis data;
    class Gmail,R2 ext;
    class Build,Image,Push,Railway,Compose,K8s infra;
```

**How it fits together:**
- **Clients** hit the platform either through the Streamlit dashboard or directly against the REST API (Swagger-documented).
- **Every request** passes through the JWT filter chain before reaching a domain module — access tokens are short-lived (15 min), refresh tokens (7 days) are server-side revocable, and the frontend silently refreshes on 401 without dropping the user's session.
- **The polling engine runs independently of request traffic** — a `TaskScheduler` re-reads each service's cron config and fans out non-blocking `WebClient` calls, so one slow or dead target never blocks checks on the others (try/catch isolation acts as a lightweight circuit breaker per check).
- **PostgreSQL** is the system of record (owner-scoped multi-tenancy via `owner_id`, Flyway-versioned schema); **Redis** only caches computed dashboard reads, keyed per user to prevent cross-tenant leakage.
- **Alerts and reports** are the two integration points that leave the cluster — Gmail SMTP for notifications/password reset, Cloudflare R2 for durable, presigned-URL report downloads.
- **CI/CD** builds and tests on every push, then ships a versioned Docker image that Railway auto-deploys in production; the same image runs locally via Docker Compose or on Kubernetes/Helm for orchestration practice.

---

## Tech Stack

| Layer | Technology |
|-------|-----------|
| Language | Java 17 |
| Framework | Spring Boot 3.5.3 |
| REST & Docs | Spring MVC, Swagger / OpenAPI 3 (springdoc 2.8.0) |
| Security | Spring Security 6 + JWT (jjwt 0.12.6) — access + refresh tokens |
| ORM | Spring Data JPA + Hibernate 6 |
| Database | PostgreSQL (Flyway migrations V1–V9) |
| HTTP Client | Spring WebClient (non-blocking, reactive) |
| Scheduling | Spring Scheduler + TaskScheduler (dynamic per-service cron) |
| Caching | Redis (`@Cacheable` on dashboard, per-user cache key) |
| Email | Gmail SMTP via `spring-boot-starter-mail` (console logger in dev) |
| Storage | Cloudflare R2 via AWS S3 SDK (local file stub in dev) |
| Logging | Logback + logstash-logback-encoder (colored console dev / JSON prod) + MDC tracing |
| Testing | JUnit 5 + Mockito + Spring MockMvc (41 tests) |
| Frontend | Python + Streamlit + Plotly |
| Build | Maven |
| Containerization | Docker + Docker Compose |
| CI/CD | GitHub Actions (build + test on PR, Docker push + Railway deploy on merge to main) |
| Deployment | Railway (managed PostgreSQL + Redis, auto-deploy from GitHub) |
| Orchestration | Kubernetes (Minikube) + Helm |

---

## Features

### Core Platform
- **Service Registry** — register, update, and deregister monitored services with full CRUD
- **Health Check Engine** — non-blocking WebClient polling on per-service cron schedules; dynamic rescheduling without restart
- **Status Classification** — UP / DEGRADED / DOWN based on HTTP status code and response time thresholds
- **Metrics & Analytics** — hourly and daily aggregation jobs, 30-day data retention, live uptime calculation
- **Alerting** — three alert rules (DOWN, 3 consecutive slow checks, 24h uptime below threshold), deduplication, auto-resolution, email notifications via Gmail SMTP
- **Reporting** — on-demand CSV report generation; uploaded to Cloudflare R2 with presigned download URLs (1-hour validity)

### Multi-tenant Product Features
- **User Management** — ADMIN can create/deactivate users; users change their own password; soft deactivation blocks login at the Spring Security level
- **JWT Lifecycle** — 15-minute access tokens + 7-day refresh tokens; silent frontend refresh on expiry; server-side revocation on logout
- **Password Reset** — forgot-password flow generates a single-use UUID token (1-hour TTL) sent via Gmail; reset invalidates the token immediately
- **Multi-tenancy** — every service is owned by the user who registered it; VIEWERs see and manage only their own services; ADMIN sees all; dashboard scoped per user with per-username Redis cache key
- **Role-based Access** — ADMIN manages users, sees all data; VIEWER manages their own services, generates their own reports

---

## Prerequisites

- Java 17+
- Maven 3.8+
- PostgreSQL 14+ running on `localhost:5432`
- Redis running on `localhost:6379`
- Python 3.9+ (for the Streamlit frontend)

Or just **Docker Desktop** to run everything via Docker Compose with a single command.

---

## Getting Started

### Option A — Docker Compose (recommended)

```bash
docker compose up --build -d
```

All services (app, PostgreSQL, Redis, Streamlit) start automatically.

- API: http://localhost:8080
- Swagger UI: http://localhost:8080/swagger-ui.html
- Streamlit Dashboard: http://localhost:8501

### Option B — Local (manual)

#### 1. Database setup

```sql
CREATE DATABASE api_monitor;
```

Flyway runs all migrations automatically on startup.

#### 2. Backend

```bash
mvn spring-boot:run
```

#### 3. Frontend

```bash
cd streamlit-frontend
pip install -r requirements.txt
streamlit run app.py
```

### Default credentials

| Username | Password | Role |
|----------|----------|------|
| admin | admin123 | ADMIN |
| viewer | viewer123 | VIEWER |

---

## Production Profile

Real email and cloud storage are activated via the `prod` Spring profile. Set the following environment variables:

```bash
export SPRING_PROFILES_ACTIVE=prod
export GMAIL_USERNAME=your@gmail.com
export GMAIL_APP_PASSWORD=your-16-char-app-password
export CLOUDFLARE_R2_ENDPOINT=https://<account-id>.r2.cloudflarestorage.com
export CLOUDFLARE_R2_ACCESS_KEY=your-access-key
export CLOUDFLARE_R2_SECRET_KEY=your-secret-key
export CLOUDFLARE_R2_BUCKET=api-monitor-reports
```

In dev (no profile set): email tokens are logged to the console, reports are saved to `./reports/`.

---

## API Overview

| Module | Endpoints |
|--------|-----------|
| Auth | `POST /api/auth/login`, `/refresh`, `/logout`, `/forgot-password`, `/reset-password` |
| Users | `GET/POST /api/users`, `PUT /api/users/{id}/deactivate`, `GET/PUT /api/users/me` |
| Services | `GET/POST /api/services`, `GET/PUT/DELETE /api/services/{id}` |
| Monitoring Config | `GET/POST/PUT/DELETE /api/services/{serviceId}/config` |
| Health Checks | `GET /api/health/{serviceId}/latest`, `/history` |
| Metrics | `GET /api/metrics/dashboard`, `/{serviceId}/history`, `/summary`, `/uptime` |
| Alerts | `GET /api/alerts/{serviceId}`, `/active`, `PUT /api/alerts/{alertId}/resolve` |
| Reports | `POST /api/reports/{serviceId}/generate`, `GET /api/reports/{serviceId}`, `/download/{filename}` |

Full interactive documentation at `http://localhost:8080/swagger-ui.html`.

---

## Project Structure

```
api-monitoring-platform/
├── src/main/java/com/raghav/monitor/
│   ├── auth/          JWT filter, Security config, refresh tokens, password reset, user management
│   ├── service/       RegisteredService + MonitoringConfig CRUD (owner-scoped)
│   ├── engine/        Scheduler, WebClient polling, health check logic
│   ├── metrics/       Aggregation jobs, trend queries, per-user Redis-cached dashboard
│   ├── alert/         Alert rules, deduplication, Gmail email integration
│   ├── report/        CSV generation, R2 storage (local stub in dev)
│   └── common/        Exception handlers, API response wrapper, request logging
├── src/main/resources/
│   ├── db/migration/  Flyway SQL migrations (V1–V9)
│   ├── application.yml
│   └── logback-spring.xml
├── src/test/          41 JUnit 5 + Mockito unit tests + MockMvc integration tests
├── streamlit-frontend/
│   ├── app.py         Login, forgot/reset password, silent token refresh
│   ├── api_client.py  HTTP client with automatic 401 → refresh → retry
│   ├── sidebar.py
│   └── pages/         Dashboard, Services, Health Checks, Alerts, Reports, Users, Profile
├── k8s/               Raw Kubernetes manifests
├── helm/api-monitor/  Helm chart with parameterized values
├── .github/workflows/ GitHub Actions CI/CD pipeline
├── Dockerfile         Multi-stage build (Maven → eclipse-temurin JRE)
├── docker-compose.yml App + PostgreSQL + Redis + Streamlit
└── COMMANDS.md        Full command reference for all deployment options
```

---

## Running Tests

```bash
mvn test
```

Requires PostgreSQL and Redis running locally (integration tests spin up the full Spring context).

---

## Key Architectural Decisions

- **WebClient over RestTemplate** — non-blocking; one slow service does not delay checks on others
- **Dynamic scheduling** — `TaskScheduler` + `ConcurrentHashMap` allows config changes without restart
- **Interface-backed stubs** — `EmailService` and `ReportStorageService` are interfaces; dev uses console/local-file impls via `@Profile("!prod")`; production beans drop in without changing service logic
- **Refresh token server-side revocation** — logout stores a revoked flag in the DB; stolen tokens cannot be used after logout
- **Multi-tenancy via ownership** — `owner_id` FK on `registered_services`; `findOrThrow` returns 404 (not 403) for cross-user access to avoid ID disclosure
- **Per-user dashboard cache** — `@Cacheable(key = "#root.target.currentUsername()")` prevents cache poisoning across tenants
- **JOIN FETCH queries** — avoids N+1 and `LazyInitializationException` when loading owner associations in list endpoints
- **MDC request tracing** — every log line carries `requestId` and `userId` for end-to-end traceability

---

## Roadmap

- [x] Phase 1 — Service Registry + DB schema + Swagger
- [x] Phase 2 — JWT Auth + Spring Security + roles
- [x] Phase 3 — Health Check Engine
- [x] Phase 4 — Metrics & Analytics + Redis
- [x] Phase 5 — Alerting + email stub
- [x] Phase 6 — Reporting + storage stub
- [x] Phase 7 — Testing + structured logging
- [x] Phase 8 — Streamlit frontend
- [x] Phase 9 — Docker + Kubernetes + Helm + GitHub Actions CI/CD
- [x] Phase 10 — User Management (ADMIN CRUD, soft deactivation, password change)
- [x] Phase 11 — Gmail SMTP email (password reset flow, transactional alerts)
- [x] Phase 12 — Refresh tokens + secure logout + silent frontend refresh
- [x] Phase 13 — Multi-tenancy (owner-scoped services, per-user dashboard)
- [x] Phase 14 — Cloudflare R2 storage (presigned CSV report downloads)
- [x] Phase 15 — Frontend polish (status badges, VIEWER self-serve, pagination)
- [x] Phase 16 — Cloud deployment (Railway — managed PostgreSQL + Redis, auto-deploy from GitHub)
- [ ] Phase 17 — Observability (Grafana Cloud — logs + metrics)
