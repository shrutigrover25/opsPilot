CREATE TABLE runbook_document (
    id          BIGSERIAL PRIMARY KEY,
    title       VARCHAR(300) NOT NULL,
    service     VARCHAR(100),
    content     TEXT NOT NULL,
    source      VARCHAR(500),
    indexed_at  TIMESTAMPTZ NOT NULL
);

CREATE TABLE agent_action (
    id           BIGSERIAL PRIMARY KEY,
    incident_id  BIGINT,
    action_type  VARCHAR(100) NOT NULL,
    status       VARCHAR(20) NOT NULL,
    payload      TEXT,
    result       TEXT,
    requested_by VARCHAR(200),
    requested_at TIMESTAMPTZ NOT NULL,
    resolved_at  TIMESTAMPTZ
);

CREATE TABLE ticket (
    id          BIGSERIAL PRIMARY KEY,
    incident_id BIGINT,
    external_id VARCHAR(200),
    title       VARCHAR(500) NOT NULL,
    description TEXT,
    provider    VARCHAR(100) NOT NULL,
    status      VARCHAR(30) NOT NULL,
    created_at  TIMESTAMPTZ NOT NULL
);
