CREATE TABLE cards (
   id             VARCHAR(40)  PRIMARY KEY,
   merchant_id    UUID         NOT NULL,
   brand          VARCHAR(20)  NOT NULL,
   last4          VARCHAR(4)   NOT NULL,
   exp_month      INTEGER      NOT NULL,
   exp_year       INTEGER      NOT NULL,
   fingerprint    VARCHAR(64)  NOT NULL,
   pan_ciphertext VARCHAR(256) NOT NULL,
   pan_iv         VARCHAR(32)  NOT NULL,
   wrapped_dek    VARCHAR(256) NOT NULL,
   dek_iv         VARCHAR(32)  NOT NULL,
   key_version    INTEGER      NOT NULL,
   created_at     TIMESTAMPTZ  NOT NULL
);

CREATE INDEX idx_cards_merchant ON cards (merchant_id);