-- Counts the writes to a Stock row: StockChangedEvent carries it, and storefront applies a snapshot only if newer.
ALTER TABLE stocks ADD COLUMN version bigint NOT NULL DEFAULT 0;
