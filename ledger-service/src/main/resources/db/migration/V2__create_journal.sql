CREATE TABLE journal_entries (
     id          UUID         PRIMARY KEY,
     reference   VARCHAR(100) NOT NULL,
     type        VARCHAR(10)  NOT NULL,
     merchant_id UUID         NOT NULL,
     payment_id  UUID         NOT NULL,
     refund_id   UUID,
     currency    VARCHAR(3)   NOT NULL,
     description VARCHAR(255),
     created_at  TIMESTAMPTZ  NOT NULL,
     CONSTRAINT uq_journal_entries_reference UNIQUE (reference),
     CONSTRAINT ck_journal_entries_type CHECK (type IN ('CAPTURE', 'REFUND'))
);

CREATE INDEX idx_journal_entries_merchant_created ON journal_entries (merchant_id, created_at DESC);

CREATE TABLE journal_lines (
       id         UUID       PRIMARY KEY,
       entry_id   UUID       NOT NULL REFERENCES journal_entries (id),
       account_id UUID       NOT NULL REFERENCES accounts (id),
       direction  VARCHAR(6) NOT NULL,
       amount     BIGINT     NOT NULL,
       CONSTRAINT ck_journal_lines_direction CHECK (direction IN ('DEBIT', 'CREDIT')),
       CONSTRAINT ck_journal_lines_amount CHECK (amount > 0)
);

CREATE INDEX idx_journal_lines_entry ON journal_lines (entry_id);
CREATE INDEX idx_journal_lines_account ON journal_lines (account_id);

-- Every entry must balance (checked at commit, once all its lines are inserted).
CREATE FUNCTION check_entry_balanced() RETURNS trigger AS $$
DECLARE
debits  BIGINT;
    credits BIGINT;
BEGIN
SELECT COALESCE(SUM(amount) FILTER (WHERE direction = 'DEBIT'), 0),
       COALESCE(SUM(amount) FILTER (WHERE direction = 'CREDIT'), 0)
INTO debits, credits
FROM journal_lines WHERE entry_id = NEW.entry_id;
IF debits <> credits THEN
        RAISE EXCEPTION 'journal entry % is not balanced (debits %, credits %)', NEW.entry_id, debits, credits;
END IF;
RETURN NULL;
END;
$$ LANGUAGE plpgsql;

CREATE CONSTRAINT TRIGGER trg_entry_balanced
    AFTER INSERT ON journal_lines
    DEFERRABLE INITIALLY DEFERRED
    FOR EACH ROW EXECUTE FUNCTION check_entry_balanced();

-- The ledger is append-only. Corrections are new reversing entries.
CREATE FUNCTION forbid_ledger_mutation() RETURNS trigger AS $$
BEGIN
    RAISE EXCEPTION 'ledger tables are append-only';
END;
$$ LANGUAGE plpgsql;

CREATE TRIGGER trg_entries_append_only
    BEFORE UPDATE OR DELETE ON journal_entries
    FOR EACH ROW EXECUTE FUNCTION forbid_ledger_mutation();

CREATE TRIGGER trg_lines_append_only
    BEFORE UPDATE OR DELETE ON journal_lines
    FOR EACH ROW EXECUTE FUNCTION forbid_ledger_mutation();