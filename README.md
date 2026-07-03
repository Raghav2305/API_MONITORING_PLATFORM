# API Health & Observability Platform

A production-grade backend platform for monitoring microservice health endpoints. Teams register their services, the platform polls them on a configurable schedule, classifies results, aggregates metrics, sends threshold-based alerts, and generates downloadable reports — all exposed through a secured REST API and a Streamlit dashboard.

Built as a portfolio project to demonstrate a broad set of backend engineering skills across the full stack of technologies used in modern Java backend development.

---

## Tech Stack

| Layer | Technology |
|-------|-----------|
| Language | Java 17 |
| Framework | Spring Boot 3.5.3 |
| REST & Docs | Spring MVC, Swagger / OpenAPI 3 (springdoc 2.8.0) |
| Security | Spring Security 6 + JWT (jjwt 0.12.6) |
| ORM | Spring Data JPA + Hibernate 6 |
| Database | PostgreSQL (Flyway migrations) |
| HTTP Client | Spring WebClient (non-blocking, reactive) |
| Scheduling | Spring Scheduler + TaskScheduler (dynamic per-service cron) |
| Caching | Redis (`@Cacheable` on dashboard, 60s TTL) |
| Email | AWS SES (stubbed with console logger in dev) |
| Storage | AWS S3 (stubbed with local file storage in dev) |
| Logging | Logback + logstash-logback-encoder (colored console dev / JSON prod) + MDC request tracing |
| Testing | JUnit 5 + Mockito + Spring MockMvc |
| Frontend | Python + Streamlit + Plotly |
| Build | Maven |
| Containerization | Docker + Docker Compose |
| CI/CD | GitHub Actions (build + test on PR, Docker push on merge to main) |
| Orchestration | Kubernetes (Minikube for local) + Helm |

---

## Features

- **Service Registry** — register, update, and deregister monitored services with full CRUD
- **Health Check Engine** — non-blocking WebClient polling on per-service cron schedules; dynamic rescheduling without restart
- **Status Classification** — UP / DEGRADED / DOWN based on HTTP status code and response time thresholds
- **Metrics & Analytics** — hourly and daily aggregation jobs, 30-day data retention, live uptime calculation
- **Alerting** — three alert rules (DOWN, 3 consecutive slow checks, 24h uptime below threshold), deduplication, auto-resolution, email notifications
- **Reporting** — on-demand CSV report generation with summary header and per-check data rows; S3-backed storage (local file stub in dev)
- **JWT Auth** — stateless JWT authentication with ADMIN and VIEWER roles enforced via `@PreAuthorize`
- **Streamlit Dashboard** — login-gated UI covering dashboard, services, health check history, alerts, and report generation/download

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

All three services (app, PostgreSQL, Redis) start automatically with health checks.

- API: http://localhost:8080
- Swagger UI: http://localhost:8080/swagger-ui.html

### Option B — Local (manual)

#### 1. Database setup

```sql
CREATE DATABASE api_monitor;
```

Flyway runs migrations automatically on startup — no manual schema setup needed.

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

Frontend available at `http://localhost:8501`

### Default credentials

| Username | Password | Role |
|----------|----------|------|
| admin | admin123 | ADMIN |
| viewer | viewer123 | VIEWER |

---

## API Overview

| Module | Endpoints |
|--------|-----------|
| Auth | `POST /api/auth/login` |
| Services | `GET/POST /api/services`, `GET/PUT/DELETE /api/services/{id}` |
| Monitoring Config | `GET/POST/PUT/DELETE /api/services/{serviceId}/config` |
| Health Checks | `GET /api/health/{serviceId}/latest`, `GET /api/health/{serviceId}/history` |
| Metrics | `GET /api/metrics/dashboard`, `GET /api/metrics/{serviceId}/history`, `/summary`, `/uptime` |
| Alerts | `GET /api/alerts/{serviceId}`, `GET /api/alerts/{serviceId}/active`, `PUT /api/alerts/{alertId}/resolve` |
| Reports | `POST /api/reports/{serviceId}/generate`, `GET /api/reports/{serviceId}`, `GET /api/reports/download/{filename}` |

Full interactive documentation available via Swagger UI when the app is running.

---

## Project Structure

```
api-monitoring-platform/
├── src/main/java/com/raghav/monitor/
│   ├── auth/          JWT filter, Spring Security config, login endpoint
│   ├── service/       RegisteredService + MonitoringConfig CRUD
│   ├── engine/        Scheduler, WebClient polling, health check logic
│   ├── metrics/       Aggregation jobs, trend queries, Redis-cached dashboard
│   ├── alert/         Alert rules, deduplication, email integration
│   ├── report/        CSV generation, storage abstraction
│   └── common/        Exception handlers, API response wrapper, request logging
├── src/main/resources/
│   ├── db/migration/  Flyway SQL migrations (V1–V4)
│   ├── application.yml
│   └── logback-spring.xml
├── src/test/          JUnit 5 + Mockito unit tests, MockMvc integration tests
├── streamlit-frontend/
│   ├── app.py
│   ├── api_client.py
│   ├── sidebar.py
│   └── pages/         Dashboard, Services, Health Checks, Alerts, Reports
├── k8s/               Raw Kubernetes manifests (namespace, secrets, postgres, redis, app)
├── helm/api-monitor/  Helm chart wrapping k8s manifests with parameterized values
├── .github/workflows/ GitHub Actions CI/CD pipeline
├── Dockerfile         Multi-stage build (Maven build → eclipse-temurin JRE runtime)
├── docker-compose.yml App + PostgreSQL + Redis with health checks
└── COMMANDS.md        Full command reference for all deployment options
```

---

## Deployment

### Docker Compose

```bash
docker compose up --build -d
```

### Kubernetes (Minikube)

```bash
minikube start
helm install api-monitor helm/api-monitor -n api-monitor --create-namespace
minikube service api-monitor-app -n api-monitor --url
```

### CI/CD

Every push triggers the GitHub Actions pipeline:
- **All branches** — Maven build + full test suite (with PostgreSQL and Redis service containers)
- **Main branch** — additionally builds and pushes `raghav2305/api-monitoring-platform:latest` to Docker Hub

---

## Key Architectural Decisions

- **WebClient over RestTemplate** — non-blocking; one slow service does not delay checks on others
- **Dynamic scheduling** — `TaskScheduler` + `ConcurrentHashMap<Long, ScheduledFuture<?>>` allows config changes to take effect at the next cycle without a restart
- **ApplicationReadyEvent over @PostConstruct** — ensures the JPA context is fully ready before the scheduler loads configs from the DB on startup
- **JOIN FETCH queries** — avoids `LazyInitializationException` when accessing associations outside a transaction in the scheduler thread
- **Interface-backed AWS stubs** — `EmailService` and `ReportStorageService` are interfaces; dev uses console/local-file impls swapped via `@Profile("!prod")`, production beans drop in without changing service logic
- **Redis error handler** — cache errors are logged and fall through to live DB queries rather than crashing the request
- **MDC request tracing** — every log line carries `requestId` and `userId` for end-to-end traceability

---

## Running Tests

```bash
mvn test
```

Requires PostgreSQL and Redis to be running (integration tests spin up the full Spring context).

---

## Roadmap

- [x] Phase 1 — Service Registry + DB schema + Swagger
- [x] Phase 2 — JWT Auth + Spring Security + roles
- [x] Phase 3 — Health Check Engine
- [x] Phase 4 — Metrics & Analytics + Redis
- [x] Phase 5 — Alerting + SES stub
- [x] Phase 6 — Reporting + S3 stub
- [x] Phase 7 — Testing + structured logging + code quality
- [x] Phase 8 — Streamlit frontend
- [x] Phase 9 — Docker + Kubernetes (Minikube) + Helm + GitHub Actions CI/CD
