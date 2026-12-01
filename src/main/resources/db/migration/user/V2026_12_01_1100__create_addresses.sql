-- A User's saved Addresses (CONTEXT.md: Address). At most one is the Default address, and the database enforces that
-- with a partial unique index. Expand-only: nothing else reads the table.
CREATE TABLE identity.addresses
(
    id             uuid         NOT NULL,
    user_id        uuid         NOT NULL,
    recipient_name varchar(100) NOT NULL,
    phone          varchar(10)  NOT NULL,
    line           varchar(255) NOT NULL,
    is_default     boolean      NOT NULL,
    created_at     timestamptz  NOT NULL,
    updated_at     timestamptz  NOT NULL,
    created_by     uuid,
    updated_by     uuid,
    version        bigint       NOT NULL,
    CONSTRAINT pk_addresses_id PRIMARY KEY (id),
    CONSTRAINT fk_addresses_user_id FOREIGN KEY (user_id) REFERENCES identity.users (id) ON DELETE CASCADE,
    CONSTRAINT ck_addresses_recipient_name CHECK (char_length(recipient_name) BETWEEN 1 AND 100),
    CONSTRAINT ck_addresses_phone CHECK (phone ~ '^0[0-9]{9}$'),
    CONSTRAINT ck_addresses_line CHECK (char_length(line) BETWEEN 12 AND 255)
);

CREATE INDEX ix_addresses_user_id ON identity.addresses (user_id);
CREATE UNIQUE INDEX uk_addresses_user_id_default ON identity.addresses (user_id) WHERE is_default;
