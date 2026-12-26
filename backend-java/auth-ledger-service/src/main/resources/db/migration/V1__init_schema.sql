-- 1. Accounts (Cardholders, Merchants, Settlement Pool)
CREATE TABLE accounts (
                          account_id        UUID PRIMARY KEY,
                          account_type      VARCHAR(20) NOT NULL CHECK (account_type IN ('CARDHOLDER', 'MERCHANT', 'SETTLEMENT_POOL')),
                          currency          CHAR(3) NOT NULL DEFAULT 'INR',
                          available_balance BIGINT NOT NULL DEFAULT 0, -- Stored in minor units (paise)
                          held_balance      BIGINT NOT NULL DEFAULT 0, -- Funds locked by active authorizations
                          version           BIGINT NOT NULL DEFAULT 0, -- For optimistic locking if needed
                          created_at        TIMESTAMPTZ NOT NULL DEFAULT NOW(),
                          CONSTRAINT non_negative_balances CHECK (available_balance >= 0 AND held_balance >= 0)
);

-- 2. Authorizations (Tracks the Two-Phase Lifecycle)
CREATE TABLE authorizations (
                                auth_id           UUID PRIMARY KEY,
                                idempotency_key   VARCHAR(100) NOT NULL UNIQUE, -- Prevents duplicate charges on retries
                                card_id           UUID NOT NULL,
                                account_id        UUID NOT NULL REFERENCES accounts(account_id),
                                merchant_id       UUID NOT NULL REFERENCES accounts(account_id),
                                amount            BIGINT NOT NULL CHECK (amount > 0),
                                currency          CHAR(3) NOT NULL DEFAULT 'INR',
                                status            VARCHAR(20) NOT NULL CHECK (status IN ('PENDING', 'CAPTURED', 'VOIDED', 'DECLINED', 'EXPIRED')),
                                fraud_score       INT NOT NULL DEFAULT 0,
                                correlation_id    UUID NOT NULL,
                                expires_at        TIMESTAMPTZ NOT NULL,
                                created_at        TIMESTAMPTZ NOT NULL DEFAULT NOW(),
                                updated_at        TIMESTAMPTZ NOT NULL DEFAULT NOW()
);

-- 3. Immutable Double-Entry Ledger (Append-Only)
CREATE TABLE ledger_entries (
                                entry_id          UUID PRIMARY KEY,
                                journal_id        UUID NOT NULL, -- Groups balanced DEBIT + CREDIT rows for one event
                                auth_id           UUID NOT NULL REFERENCES authorizations(auth_id),
                                account_id        UUID NOT NULL REFERENCES accounts(account_id),
                                direction         VARCHAR(6) NOT NULL CHECK (direction IN ('DEBIT', 'CREDIT')),
                                amount            BIGINT NOT NULL CHECK (amount > 0),
                                created_at        TIMESTAMPTZ NOT NULL DEFAULT NOW()
);

CREATE INDEX idx_ledger_journal ON ledger_entries(journal_id);
CREATE INDEX idx_ledger_account ON ledger_entries(account_id, created_at);

-- 4. Transactional Outbox (Solves the Dual-Write Problem)
CREATE TABLE outbox_events (
                               event_id          UUID PRIMARY KEY,
                               aggregate_type    VARCHAR(50) NOT NULL, -- e.g., 'AUTHORIZATION'
                               aggregate_id      UUID NOT NULL,        -- card_id (used as Kafka partition key)
                               event_type        VARCHAR(50) NOT NULL, -- e.g., 'AUTH_APPROVED', 'AUTH_CAPTURED'
                               payload           JSONB NOT NULL,
                               published         BOOLEAN NOT NULL DEFAULT FALSE,
                               created_at        TIMESTAMPTZ NOT NULL DEFAULT NOW()
);

CREATE INDEX idx_outbox_unpublished ON outbox_events(created_at) WHERE published = FALSE;