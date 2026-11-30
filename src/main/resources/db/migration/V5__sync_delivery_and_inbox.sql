ALTER TABLE sync_outbox
    ADD COLUMN next_attempt_at DATETIME(6) NULL AFTER attempt_count,
    ADD COLUMN sent_at DATETIME(6) NULL AFTER created_at,
    ADD COLUMN lock_token CHAR(36) NULL AFTER last_error,
    ADD COLUMN lock_until DATETIME(6) NULL AFTER lock_token;

UPDATE sync_outbox SET next_attempt_at=created_at WHERE next_attempt_at IS NULL;

ALTER TABLE sync_outbox
    MODIFY COLUMN next_attempt_at DATETIME(6) NOT NULL DEFAULT CURRENT_TIMESTAMP(6);

CREATE INDEX ix_outbox_dispatch
    ON sync_outbox(status,next_attempt_at,lock_until,created_at);

CREATE TABLE sync_inbox (
    event_id CHAR(36) NOT NULL,
    source_instance_id VARCHAR(100) NOT NULL,
    aggregate_type VARCHAR(60) NOT NULL,
    aggregate_id VARCHAR(80) NOT NULL,
    event_type VARCHAR(80) NOT NULL,
    payload JSON NOT NULL,
    payload_hash CHAR(64) NOT NULL,
    schema_version INT NOT NULL,
    occurred_at DATETIME(6) NOT NULL,
    received_at DATETIME(6) NOT NULL,
    PRIMARY KEY(event_id),
    KEY ix_sync_inbox_received(received_at),
    KEY ix_sync_inbox_aggregate(aggregate_type,aggregate_id,occurred_at)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci;
