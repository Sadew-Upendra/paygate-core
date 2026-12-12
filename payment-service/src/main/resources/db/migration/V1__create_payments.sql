CREATE TABLE payments (
                          id                 UUID PRIMARY KEY,
                          merchant_id        UUID         NOT NULL,
                          amount             BIGINT       NOT NULL,
                          currency           VARCHAR(3)   NOT NULL,
                          status             VARCHAR(20)  NOT NULL,
                          capture_method     VARCHAR(10)  NOT NULL,
                          payment_method     VARCHAR(64)  NOT NULL,
                          description        VARCHAR(255),
                          idempotency_key    VARCHAR(255) NOT NULL,
                          failure_code       VARCHAR(64),
                          failure_message    VARCHAR(255),
                          acquirer_reference VARCHAR(64),
                          authorized_at      TIMESTAMPTZ,
                          captured_at        TIMESTAMPTZ,
                          voided_at          TIMESTAMPTZ,
                          created_at         TIMESTAMPTZ  NOT NULL,
                          updated_at         TIMESTAMPTZ  NOT NULL,
                          version            BIGINT       NOT NULL,
                          CONSTRAINT uq_payments_idempotency UNIQUE (merchant_id, idempotency_key),
                          CONSTRAINT ck_payments_amount CHECK (amount > 0),
                          CONSTRAINT ck_payments_status CHECK (status IN
                                                               ('CREATED', 'AUTHORIZED', 'DECLINED', 'FAILED', 'CAPTURED', 'VOIDED')),
                          CONSTRAINT ck_payments_capture_method CHECK (capture_method IN ('AUTOMATIC', 'MANUAL'))
);

CREATE INDEX idx_payments_merchant_created ON payments (merchant_id, created_at DESC);