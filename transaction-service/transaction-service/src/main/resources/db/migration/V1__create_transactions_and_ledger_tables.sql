CREATE TABLE IF NOT EXISTS transactions (
    id                    UUID PRIMARY KEY,
    amount                NUMERIC(19, 4) NOT NULL,
    created_at            TIMESTAMP(6) WITH TIME ZONE NOT NULL,
    currency              VARCHAR(3) NOT NULL,
    destination_wallet_id UUID NOT NULL,
    failure_reason        TEXT,
    idempotency_key       VARCHAR(255) NOT NULL UNIQUE,
    source_wallet_id      UUID NOT NULL,
    status                VARCHAR(20) NOT NULL,
    updated_at            TIMESTAMP(6) WITH TIME ZONE NOT NULL,
    version               BIGINT NOT NULL,
    CONSTRAINT transactions_status_check
        CHECK (status IN ('PENDING', 'COMPLETED', 'FAILED'))
);

CREATE TABLE IF NOT EXISTS ledger_entries (
    id             UUID PRIMARY KEY,
    amount         NUMERIC(19, 4) NOT NULL,
    created_at     TIMESTAMP(6) WITH TIME ZONE NOT NULL,
    currency       VARCHAR(3) NOT NULL,
    entry_type     VARCHAR(10) NOT NULL,
    transaction_id UUID NOT NULL,
    wallet_id      UUID NOT NULL,
    CONSTRAINT ledger_entries_entry_type_check
        CHECK (entry_type IN ('DEBIT', 'CREDIT'))
);