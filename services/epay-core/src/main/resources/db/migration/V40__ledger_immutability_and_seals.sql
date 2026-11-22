-- Posted financial history is append-only. Corrections are new journals (reversals, refunds,
-- adjustments), never edits. These triggers enforce that in the database itself, so no
-- application bug, script or manual session can rewrite the ledger.
CREATE OR REPLACE FUNCTION epay_ledger.reject_ledger_mutation() RETURNS trigger
    LANGUAGE plpgsql AS
$$
BEGIN
    RAISE EXCEPTION 'LEDGER_IMMUTABLE: % on %.% is not allowed; post a correcting journal instead',
        TG_OP, TG_TABLE_SCHEMA, TG_TABLE_NAME
        USING ERRCODE = 'insufficient_privilege';
END;
$$;

CREATE TRIGGER trg_transactions_immutable
    BEFORE UPDATE OR DELETE ON epay_ledger.transactions
    FOR EACH ROW EXECUTE FUNCTION epay_ledger.reject_ledger_mutation();
CREATE TRIGGER trg_transactions_no_truncate
    BEFORE TRUNCATE ON epay_ledger.transactions
    FOR EACH STATEMENT EXECUTE FUNCTION epay_ledger.reject_ledger_mutation();

CREATE TRIGGER trg_journal_entries_immutable
    BEFORE UPDATE OR DELETE ON epay_ledger.journal_entries
    FOR EACH ROW EXECUTE FUNCTION epay_ledger.reject_ledger_mutation();
CREATE TRIGGER trg_journal_entries_no_truncate
    BEFORE TRUNCATE ON epay_ledger.journal_entries
    FOR EACH STATEMENT EXECUTE FUNCTION epay_ledger.reject_ledger_mutation();

CREATE TRIGGER trg_journal_lines_immutable
    BEFORE UPDATE OR DELETE ON epay_ledger.journal_lines
    FOR EACH ROW EXECUTE FUNCTION epay_ledger.reject_ledger_mutation();
CREATE TRIGGER trg_journal_lines_no_truncate
    BEFORE TRUNCATE ON epay_ledger.journal_lines
    FOR EACH STATEMENT EXECUTE FUNCTION epay_ledger.reject_ledger_mutation();

-- Tamper evidence: every journal is sealed into a SHA-256 hash chain. A seal covers the journal
-- header and all its lines; each seal also covers the previous seal, so changing, inserting or
-- removing any sealed journal breaks every later seal.
CREATE TABLE epay_ledger.journal_seals (
    seal_seq BIGSERIAL PRIMARY KEY,
    journal_entry_id UUID NOT NULL UNIQUE REFERENCES epay_ledger.journal_entries(id),
    content_hash CHAR(64) NOT NULL,
    prev_seal_hash CHAR(64) NOT NULL,
    seal_hash CHAR(64) NOT NULL UNIQUE,
    sealed_at TIMESTAMPTZ NOT NULL DEFAULT now()
);

CREATE TRIGGER trg_journal_seals_immutable
    BEFORE UPDATE OR DELETE ON epay_ledger.journal_seals
    FOR EACH ROW EXECUTE FUNCTION epay_ledger.reject_ledger_mutation();
CREATE TRIGGER trg_journal_seals_no_truncate
    BEFORE TRUNCATE ON epay_ledger.journal_seals
    FOR EACH STATEMENT EXECUTE FUNCTION epay_ledger.reject_ledger_mutation();

CREATE INDEX IF NOT EXISTS ix_journal_entries_created ON epay_ledger.journal_entries (created_at, id);
