CREATE TABLE payment_events (
                                id          UUID PRIMARY KEY,
                                payment_id  UUID        NOT NULL REFERENCES payments (id),
                                from_status VARCHAR(20),
                                to_status   VARCHAR(20) NOT NULL,
                                reason      VARCHAR(255),
                                created_at  TIMESTAMPTZ NOT NULL
);

CREATE INDEX idx_payment_events_payment ON payment_events (payment_id, created_at);