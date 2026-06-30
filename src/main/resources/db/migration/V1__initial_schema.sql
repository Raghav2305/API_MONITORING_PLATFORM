-- Users (auth — populated in Phase 2, table created now)
CREATE TABLE users (
    id            BIGSERIAL PRIMARY KEY,
    username      VARCHAR(100) UNIQUE NOT NULL,
    password_hash VARCHAR(255)        NOT NULL,
    role          VARCHAR(20)         NOT NULL
);

-- Service registry
CREATE TABLE registered_services (
    id          BIGSERIAL PRIMARY KEY,
    name        VARCHAR(100) NOT NULL,
    base_url    VARCHAR(500) NOT NULL,
    owner_email VARCHAR(255) NOT NULL,
    active      BOOLEAN      NOT NULL DEFAULT TRUE,
    created_at  TIMESTAMP    NOT NULL DEFAULT now()
);

-- Per-service monitoring config (one-to-one with registered_services)
CREATE TABLE monitoring_configs (
    id                   BIGSERIAL PRIMARY KEY,
    service_id           BIGINT  NOT NULL REFERENCES registered_services (id) ON DELETE CASCADE,
    cron_expr            VARCHAR(100) NOT NULL,
    timeout_ms           INT          NOT NULL DEFAULT 5000,
    expected_status_code INT          NOT NULL DEFAULT 200,
    alert_email          VARCHAR(255),
    CONSTRAINT uq_monitoring_config_service UNIQUE (service_id)
);

-- Raw health check results (retained 30 days — cleanup job added in Phase 4)
CREATE TABLE health_check_results (
    id               BIGSERIAL PRIMARY KEY,
    service_id       BIGINT      NOT NULL REFERENCES registered_services (id) ON DELETE CASCADE,
    status           VARCHAR(20) NOT NULL,
    response_time_ms BIGINT,
    http_status      INT,
    checked_at       TIMESTAMP   NOT NULL DEFAULT now()
);

CREATE INDEX idx_health_check_service_checked ON health_check_results (service_id, checked_at DESC);

-- Hourly/daily aggregated summaries
CREATE TABLE service_metrics_summary (
    id              BIGSERIAL PRIMARY KEY,
    service_id      BIGINT         NOT NULL REFERENCES registered_services (id) ON DELETE CASCADE,
    period_type     VARCHAR(10)    NOT NULL,
    avg_response_ms DOUBLE PRECISION,
    uptime_pct      DOUBLE PRECISION,
    total_checks    INT,
    failure_count   INT,
    period_start    TIMESTAMP      NOT NULL,
    CONSTRAINT uq_metrics_summary_service_period UNIQUE (service_id, period_type, period_start)
);

CREATE INDEX idx_metrics_summary_service_period ON service_metrics_summary (service_id, period_type, period_start DESC);

-- Alert history
CREATE TABLE alert_logs (
    id             BIGSERIAL PRIMARY KEY,
    service_id     BIGINT      NOT NULL REFERENCES registered_services (id) ON DELETE CASCADE,
    alert_type     VARCHAR(50) NOT NULL,
    triggered_at   TIMESTAMP   NOT NULL DEFAULT now(),
    resolved_at    TIMESTAMP,
    notified_email VARCHAR(255),
    resolved       BOOLEAN     NOT NULL DEFAULT FALSE
);

CREATE INDEX idx_alert_logs_service ON alert_logs (service_id, resolved, triggered_at DESC);
