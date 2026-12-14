DROP TABLE IF EXISTS outbox_events;
CREATE TABLE outbox_events (
                               id           VARCHAR(36) PRIMARY KEY,
                               aggregate_id VARCHAR(36) NOT NULL,
                               event_type   VARCHAR(50) NOT NULL,
                               payload      TEXT        NOT NULL,
                               status       VARCHAR(20) NOT NULL,
                               created_at   TIMESTAMP   NOT NULL,
                               locked_until TIMESTAMP
);
CREATE INDEX idx_outbox_lease ON outbox_events (status, locked_until)
    WHERE status IN ('PENDING', 'IN_FLIGHT');
CREATE INDEX idx_outbox_done_created ON outbox_events (created_at) WHERE status = 'DONE';