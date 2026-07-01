CREATE TABLE reports (
    id              BIGSERIAL PRIMARY KEY,
    service_id      BIGINT         NOT NULL REFERENCES registered_services (id) ON DELETE CASCADE,
    filename        VARCHAR(255)   NOT NULL,
    storage_location VARCHAR(500)  NOT NULL,
    period_from     TIMESTAMP      NOT NULL,
    period_to       TIMESTAMP      NOT NULL,
    row_count       INT            NOT NULL DEFAULT 0,
    generated_at    TIMESTAMP      NOT NULL DEFAULT now()
);

CREATE INDEX idx_reports_service ON reports (service_id, generated_at DESC);
