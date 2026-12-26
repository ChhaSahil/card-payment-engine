CREATE TABLE IF NOT EXISTS frozen_cards (
    card_id UUID PRIMARY KEY,
    reason VARCHAR(255),
    frozen_at TIMESTAMPTZ NOT NULL
);
