-- A Buyer's use of a voucher at checkout (CONTEXT.md: Redemption). created_at is the Redemption time. order_id is set
-- for a Shop voucher and null for a Platform voucher, which belongs to the whole Checkout. The unique pair is the
-- once-per-Buyer rule; a Redemption insert is ON CONFLICT DO NOTHING on it. A row is deleted only when its usage is
-- released (Cancellation or Checkout expiry), a deliberate hard delete: the Order keeps its amounts and voucher codes.
CREATE TABLE voucher_redemptions
(
    id          uuid           NOT NULL,
    voucher_id  uuid           NOT NULL,
    user_id     uuid           NOT NULL,
    checkout_id uuid           NOT NULL,
    order_id    uuid,
    discount    numeric(19, 2) NOT NULL,
    currency    char(3)        NOT NULL,
    created_at  timestamptz    NOT NULL,
    updated_at  timestamptz    NOT NULL,
    CONSTRAINT pk_voucher_redemptions_id PRIMARY KEY (id),
    CONSTRAINT fk_voucher_redemptions_voucher_id FOREIGN KEY (voucher_id) REFERENCES vouchers (id),
    CONSTRAINT fk_voucher_redemptions_user_id FOREIGN KEY (user_id) REFERENCES users (id),
    CONSTRAINT fk_voucher_redemptions_checkout_id FOREIGN KEY (checkout_id) REFERENCES checkouts (id),
    CONSTRAINT fk_voucher_redemptions_order_id FOREIGN KEY (order_id) REFERENCES orders (id),
    CONSTRAINT uk_voucher_redemptions_voucher_id_user_id UNIQUE (voucher_id, user_id),
    CONSTRAINT ck_voucher_redemptions_discount CHECK (discount >= 0)
);

CREATE INDEX ix_voucher_redemptions_user_id ON voucher_redemptions (user_id);
CREATE INDEX ix_voucher_redemptions_checkout_id ON voucher_redemptions (checkout_id);
CREATE INDEX ix_voucher_redemptions_order_id ON voucher_redemptions (order_id);
