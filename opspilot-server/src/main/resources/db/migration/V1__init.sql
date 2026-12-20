CREATE EXTENSION IF NOT EXISTS vector;
CREATE EXTENSION IF NOT EXISTS hstore;
CREATE EXTENSION IF NOT EXISTS "uuid-ossp";

-- One row per distinct error (same root exception + same in-app call path).
CREATE TABLE incident (
    id               BIGSERIAL PRIMARY KEY,
    fingerprint      VARCHAR(64)  NOT NULL UNIQUE,
    service          VARCHAR(100) NOT NULL,
    exception_type   VARCHAR(300) NOT NULL,
    message_pattern  TEXT,
    culprit          VARCHAR(500),
    status           VARCHAR(20)  NOT NULL,
    analysis_status  VARCHAR(20)  NOT NULL,
    occurrence_count BIGINT       NOT NULL DEFAULT 0,
    first_seen       TIMESTAMPTZ  NOT NULL,
    last_seen        TIMESTAMPTZ  NOT NULL,
    last_alerted_at  TIMESTAMPTZ,
    resolved_at      TIMESTAMPTZ
);

CREATE INDEX idx_incident_service_last_seen ON incident (service, last_seen DESC);

-- Every single error event that was grouped into an incident.
CREATE TABLE occurrence (
    id           BIGSERIAL PRIMARY KEY,
    incident_id  BIGINT       NOT NULL REFERENCES incident (id) ON DELETE CASCADE,
    occurred_at  TIMESTAMPTZ  NOT NULL,
    logger       VARCHAR(300),
    thread       VARCHAR(200),
    trace_id     VARCHAR(100),
    message      TEXT,
    stack_trace  TEXT         NOT NULL,
    recent_logs  TEXT
);

CREATE INDEX idx_occurrence_incident_time ON occurrence (incident_id, occurred_at DESC);

-- AI root cause analyses (an incident can be re-analysed after a code change).
CREATE TABLE analysis (
    id             BIGSERIAL PRIMARY KEY,
    incident_id    BIGINT       NOT NULL REFERENCES incident (id) ON DELETE CASCADE,
    summary        TEXT         NOT NULL,
    root_cause     TEXT         NOT NULL,
    category       VARCHAR(50),
    suspect_file   VARCHAR(500),
    suspect_method VARCHAR(300),
    suspect_line   INTEGER,
    suggested_fix  TEXT,
    patch          TEXT,
    confidence     VARCHAR(10),
    model          VARCHAR(100),
    evidence       TEXT,
    duration_ms    BIGINT,
    created_at     TIMESTAMPTZ  NOT NULL
);

CREATE INDEX idx_analysis_incident ON analysis (incident_id, created_at DESC);

-- Raw source files of the indexed services, used to show the exact failing lines.
CREATE TABLE source_file (
    id            BIGSERIAL PRIMARY KEY,
    service       VARCHAR(100) NOT NULL,
    class_name    VARCHAR(500) NOT NULL,
    path          VARCHAR(1000) NOT NULL,
    content       TEXT         NOT NULL,
    indexed_at    TIMESTAMPTZ  NOT NULL,
    UNIQUE (service, class_name)
);

-- Spring AI pgvector store: one row per method-level code chunk.
CREATE TABLE vector_store (
    id        UUID PRIMARY KEY DEFAULT uuid_generate_v4(),
    content   TEXT,
    metadata  JSON,
    embedding vector(768)
);

CREATE INDEX vector_store_embedding_idx ON vector_store USING HNSW (embedding vector_cosine_ops);
