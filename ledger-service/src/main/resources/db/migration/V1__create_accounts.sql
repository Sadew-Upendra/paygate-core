CREATE TABLE accounts (
      id          UUID        PRIMARY KEY,
      code        VARCHAR(40) NOT NULL,
      type        VARCHAR(10) NOT NULL,
      merchant_id UUID        NOT NULL,   -- nil UUID (all zeros) for platform-owned accounts
      currency    VARCHAR(3)  NOT NULL,
      created_at  TIMESTAMPTZ NOT NULL,
      CONSTRAINT uq_accounts UNIQUE (code, merchant_id, currency),
      CONSTRAINT ck_accounts_type CHECK (type IN ('ASSET', 'LIABILITY', 'REVENUE'))
);