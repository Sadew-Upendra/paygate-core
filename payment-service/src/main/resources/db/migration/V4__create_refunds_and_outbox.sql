ALTER TABLE payments DROP CONSTRAINT ck_payments_status;

ALTER TABLE payments ADD CONSTRAINT ck_payments_status CHECK (status IN
      ('CREATED', 'AUTHORIZED', 'DECLINED', 'FAILED', 'CAPTURING', 'CAPTURED',
       'VOIDING', 'VOIDED', 'PARTIALLY_REFUNDED', 'REFUNDED'));

CREATE TABLE refunds (
     id              UUID         PRIMARY KEY,
     payment_id      UUID         NOT NULL REFERENCES payments (id),
     merchant_id     UUID         NOT NULL,
     amount          BIGINT       NOT NULL,
     currency        VARCHAR(3)   NOT NULL,
     status          VARCHAR(12)  NOT NULL,
     reason          VARCHAR(255),
     idempotency_key VARCHAR(255) NOT NULL,
     failure_message VARCHAR(255),
     created_at      TIMESTAMPTZ  NOT NULL,
     updated_at      TIMESTAMPTZ  NOT NULL,
     version         BIGINT       NOT NULL,
     CONSTRAINT uq_refunds_idempotency UNIQUE (merchant_id, idempotency_key),
     CONSTRAINT ck_refunds_amount CHECK (amount > 0),
     CONSTRAINT ck_refunds_status CHECK (status IN ('PENDING', 'SUCCEEDED', 'FAILED'))
);

CREATE INDEX idx_refunds_payment ON refunds (payment_id);

CREATE TABLE outbox_events (
       id              UUID          PRIMARY KEY,
       aggregate_id    UUID          NOT NULL,
       type            VARCHAR(40)   NOT NULL,
       payload         VARCHAR(2000) NOT NULL,
       status          VARCHAR(10)   NOT NULL,
       attempts        INTEGER       NOT NULL,
       next_attempt_at TIMESTAMPTZ   NOT NULL,
       last_error      VARCHAR(500),
       created_at      TIMESTAMPTZ   NOT NULL,
       sent_at         TIMESTAMPTZ,
       CONSTRAINT ck_outbox_status CHECK (status IN ('PENDING', 'SENT', 'DEAD'))
);

CREATE INDEX idx_outbox_pending ON outbox_events (next_attempt_at) WHERE status = 'PENDING';