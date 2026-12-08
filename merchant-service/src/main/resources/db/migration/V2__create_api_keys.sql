CREATE TABLE api_keys (
    id           UUID PRIMARY KEY,
    merchant_id  UUID        NOT NULL REFERENCES merchants (id),
    key_prefix   VARCHAR(32) NOT NULL,
    key_hash     VARCHAR(64) NOT NULL,
    mode         VARCHAR(10) NOT NULL,
    status       VARCHAR(10) NOT NULL,
    label        VARCHAR(60),
    last_used_at TIMESTAMPTZ,
    created_at   TIMESTAMPTZ NOT NULL,
    revoked_at   TIMESTAMPTZ,
    CONSTRAINT uq_api_keys_prefix UNIQUE (key_prefix),
    CONSTRAINT ck_api_keys_mode CHECK (mode IN ('TEST', 'LIVE')),
    CONSTRAINT ck_api_keys_status CHECK (status IN ('ACTIVE', 'REVOKED'))
);

CREATE INDEX idx_api_keys_merchant ON api_keys (merchant_id);