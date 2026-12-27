-- A Buyer's Claim of a code-only Platform voucher (CONTEXT.md: Claim). created_at is the Claim time. Claims are never
-- deleted. A repeat Claim is INSERT ... ON CONFLICT DO NOTHING on the unique pair.
CREATE TABLE voucher_claims
(
    id         uuid        NOT NULL,
    voucher_id uuid        NOT NULL,
    user_id    uuid        NOT NULL,
    created_at timestamptz NOT NULL,
    updated_at timestamptz NOT NULL,
    CONSTRAINT pk_voucher_claims_id PRIMARY KEY (id),
    CONSTRAINT fk_voucher_claims_voucher_id FOREIGN KEY (voucher_id) REFERENCES vouchers (id),
    CONSTRAINT fk_voucher_claims_user_id FOREIGN KEY (user_id) REFERENCES users (id),
    CONSTRAINT uk_voucher_claims_voucher_id_user_id UNIQUE (voucher_id, user_id)
);

CREATE INDEX ix_voucher_claims_user_id ON voucher_claims (user_id);
