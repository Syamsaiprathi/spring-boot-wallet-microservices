CREATE TABLE transactions (
    id                    UUID PRIMARY KEY,
    idempotency_key       VARCHAR(255)   NOT NULL,
    source_wallet_id      UUID           NOT NULL,
    destination_wallet_id UUID           NOT NULL,
    amount                NUMERIC(19, 4) NOT NULL,
    currency              VARCHAR(3)     NOT NULL,
    status                VARCHAR(20)    NOT NULL,
    failure_reason        TEXT,
    version               BIGINT         NOT NULL DEFAULT 0,
    created_at            TIMESTAMPTZ    NOT NULL DEFAULT NOW(),
    updated_at            TIMESTAMPTZ    NOT NULL DEFAULT NOW(),

    CONSTRAINT uq_transactions_idempotency_key UNIQUE (idempotency_key),
    CONSTRAINT chk_transactions_amount_positive CHECK (amount > 0),
    CONSTRAINT chk_transactions_different_wallets CHECK (source_wallet_id <> destination_wallet_id),
    CONSTRAINT chk_transactions_status CHECK (status IN ('PENDING', 'COMPLETED', 'FAILED'))
);

CREATE TABLE ledger_entries (
    id             UUID PRIMARY KEY,
    transaction_id UUID           NOT NULL,
    wallet_id      UUID           NOT NULL,
    entry_type     VARCHAR(10)    NOT NULL,
    amount         NUMERIC(19, 4) NOT NULL,
    currency       VARCHAR(3)     NOT NULL,
    created_at     TIMESTAMPTZ    NOT NULL DEFAULT NOW(),

    CONSTRAINT fk_ledger_entries_transaction FOREIGN KEY (transaction_id) REFERENCES transactions (id),
    CONSTRAINT chk_ledger_entries_amount_positive CHECK (amount > 0),
    CONSTRAINT chk_ledger_entries_type CHECK (entry_type IN ('DEBIT', 'CREDIT'))
);

-- Lookup indexes for wallet history and ledger audits
CREATE INDEX idx_transactions_source_wallet ON transactions (source_wallet_id);
CREATE INDEX idx_transactions_destination_wallet ON transactions (destination_wallet_id);
CREATE INDEX idx_ledger_entries_transaction_id ON ledger_entries (transaction_id);
CREATE INDEX idx_ledger_entries_wallet_id ON ledger_entries (wallet_id);