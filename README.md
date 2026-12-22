# API Health & Observability Platform

A production-grade platform for monitoring microservice health endpoints. Teams register their services, the platform polls them on a configurable schedule, classifies results, aggregates metrics, sends threshold-based alerts, and generates downloadable reports — all exposed through a secured REST API and a Streamlit dashboard.

Built as a portfolio project demonstrating a broad set of backend engineering skills, then evolved into a fully multi-tenant product with real cloud integrations.

---

## Live Demo

| Service | URL |
|---------|-----|
| Streamlit Dashboard | https://glistening-appreciation-production-2634.up.railway.app |
| REST API / Swagger | https://apimonitoringplatform-production.up.railway.app/swagger-ui.html |

**Default credentials:** `admin` / `admin123`

---

## Architecture

<p align="center">
  <img src="assets/architecture.svg" alt="API Health & Observability Platform — system architecture diagram" width="100%">
</p>

**How it fits together:**
- **Clients** hit the platform either through the Streamlit dashboard or directly against the REST API (Swagger-documented).
- **Every request** passes through the JWT filter chain before reaching a domain module — access tokens are short-lived (15 min), refresh tokens (7 days) are server-side revocable, and the frontend silently refreshes on 401 without dropping the user's session.
- **Polling** runs on ten dedicated worker threads. Each worker waits for a WebClient GET with a per-service timeout. Maintenance jobs and schedule changes use a separate pool.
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
| HTTP Client | Spring WebClient with per-request timeout and cancellation |
| Scheduling | Spring Scheduler + TaskScheduler (dynamic per-service cron) |
| Caching | Redis (`@Cacheable` on dashboard, per-user cache key) |
| Email | Gmail SMTP via `spring-boot-starter-mail` (console logger in dev) |
| Storage | Cloudflare R2 via AWS S3 SDK (local file stub in dev) |
| Logging | Logback + logstash-logback-encoder (colored console dev / JSON prod) + MDC tracing |
| Testing | JUnit 5 + Mockito + Spring MockMvc, Awaitility |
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
- **Health Check Engine** — configurable cron schedules, pause and resume, automatic schedule repair
- **Status Classification** — UP / DEGRADED / DOWN based on HTTP status code and response time thresholds
- **Metrics & Analytics** — hourly and daily aggregation jobs, 30-day data retention, live uptime calculation
- **Alerting** — three alert rules (DOWN, 3 consecutive slow checks, 24h uptime below threshold), deduplication, auto-resolution, email notifications via Gmail SMTP
- **Reporting** — on-demand CSV report generation; uploaded to Cloudflare R2 with presigned download URLs (1-hour validity)

### Multi-tenant Product Features
- **User Management** — ADMIN can create/deactivate users; users change their own password; soft deactivation blocks login at the Spring Security level
- **JWT Lifecycle** — 15-minute access tokens + 7-day refresh tokens; silent frontend refresh on expiry; server-side revocation on logout
- **Password Reset** — forgot-password flow generates a single-use UUID token (1-hour TTL) sent via Gmail; reset invalidates the token immediately
- **Multi-tenancy** — viewers manage their own services and admins can access all services. Dashboard cache entries are scoped by account ID and role.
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

## Tenant isolation

Each user account is a tenant. Registration assigns ownership from the authenticated account. Names and contact email addresses can be shared across accounts. Neither field grants access. Only admins can access legacy services without an owner.

| Operation | VIEWER | ADMIN |
|---|---|---|
| List, read, update or deregister services | Own services | All services |
| Read configuration, checks, metrics and alerts | Own services | All services |
| Generate, list or download reports | Own services | All services |
| Include a monitoring configuration at registration | Yes | Yes |
| Create, edit or delete configuration through the config API | No | Yes |
| Manually resolve alerts, trigger aggregation or manage users | No | Yes |

Unauthenticated requests receive HTTP 401. Admin-only operations return 403 for viewers. For operations available to viewers, another account's service or report returns the same 404 as a missing resource. These rules also cover inactive services and retained history. Deactivated accounts cannot use existing access or refresh tokens while disabled.

The backend authorizes report access before reading a local file or issuing a Cloudflare R2 link. An issued R2 link grants access to anyone holding it for up to one hour. Keep these links private.

## Polling lifecycle

A service needs both `active=true` and a monitoring configuration to poll. Use a six-field Spring cron expression in the backend's default time zone. For example, `0 */5 * * * *` runs every five minutes and `*/5 * * * * *` runs every five seconds. Invalid expressions and schedules with no future execution return HTTP 400.

| Action | Behavior |
|---|---|
| Pause with `PUT /api/services/{id}` and `{"active":false}` | Stops polling and preserves the configuration and history. |
| Resume with `PUT /api/services/{id}` and `{"active":true}` | Schedules the next matching time if a configuration exists. |
| Deregister with `DELETE /api/services/{id}` | Soft-deletes the service using the same inactive flag as pause. |
| Delete `/api/services/{id}/config` | Stops polling until a new configuration is created for an active service. |
| Change the URL or monitoring configuration | Cancels the old task and reloads the committed settings. Editing an inactive service keeps it stopped. |

A check already sent to a target may still appear in its access log. Stopping the task cancels the client wait and discards superseded results. Existing check history remains visible. A slow check skips missed ticks, so the service never builds up a backlog.

Run **one polling backend replica per database**. Each process maintains its own schedules and multiple replicas can issue duplicate requests. At startup and every minute, the backend compares the local schedules with active configurations in PostgreSQL. It logs and skips malformed stored schedules so healthy services can continue polling.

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

Use a dedicated PostgreSQL test database and Redis instance. Integration tests start the full Spring context, including scheduled jobs. `TenantIsolationIntegrationTest` exercises the API with signed tokens for two viewers and an admin, real database queries and Redis cache reads. It mocks report storage and checks both file and redirect responses.

Run the service label tests from `streamlit-frontend` with `python3 -m unittest discover -s tests`.

---

## Key Architectural Decisions

- **Polling isolation** — database transactions never span the HTTP request. A short transaction checks the active service and configuration again before saving a result. Alert evaluation runs after commit.
- **Dynamic scheduling** — committed changes invalidate the previous task and reload the service from PostgreSQL. Rolled-back changes leave the existing task in place.
- **Interface-backed stubs** — `EmailService` and `ReportStorageService` are interfaces; dev uses console/local-file impls via `@Profile("!prod")`; production beans drop in without changing service logic
- **Refresh token server-side revocation** — logout stores a revoked flag in the DB; stolen tokens cannot be used after logout
- **Multi-tenancy via ownership** — `ServiceAccess` applies the ownership policy to user requests. Polling and aggregation remain system-wide background jobs.
- **Per-user dashboard cache** — `ServiceAccess.dashboardKey()` separates viewer and administrator data, including after role changes.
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
