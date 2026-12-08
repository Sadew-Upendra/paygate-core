CREATE TABLE merchants (
    id            UUID PRIMARY KEY,
    business_name VARCHAR(120) NOT NULL,
    email         VARCHAR(254) NOT NULL,
    country       VARCHAR(2)   NOT NULL,
    status        VARCHAR(20)  NOT NULL,
    created_at    TIMESTAMPTZ  NOT NULL,
    updated_at    TIMESTAMPTZ  NOT NULL,
    CONSTRAINT uq_merchants_email UNIQUE (email),
    CONSTRAINT ck_merchants_status CHECK (status IN ('ACTIVE', 'SUSPENDED'))
);