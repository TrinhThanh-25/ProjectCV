-- Initialize existing rows without changing business data.
-- Hibernate manages subsequent version increments and rejects stale updates.
ALTER TABLE users ADD COLUMN version BIGINT NOT NULL DEFAULT 0;
ALTER TABLE reviews ADD COLUMN version BIGINT NOT NULL DEFAULT 0;
