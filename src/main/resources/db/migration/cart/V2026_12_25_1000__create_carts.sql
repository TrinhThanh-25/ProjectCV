-- A User's Cart header, created on first use, holding the applied Platform voucher (CONTEXT.md: Cart). The Cart items stay
-- in cart_items. A Shop voucher applied to the Cart is a child row. Neither voucher is Redeemed until checkout.
CREATE TABLE carts
(
    id                  uuid        NOT NULL,
    user_id             uuid        NOT NULL,
    platform_voucher_id uuid,
    created_at          timestamptz NOT NULL,
    updated_at          timestamptz NOT NULL,
    created_by          uuid,
    updated_by          uuid,
    version             bigint      NOT NULL,
    CONSTRAINT pk_carts_id PRIMARY KEY (id),
    CONSTRAINT fk_carts_user_id FOREIGN KEY (user_id) REFERENCES users (id),
    CONSTRAINT fk_carts_platform_voucher_id FOREIGN KEY (platform_voucher_id) REFERENCES vouchers (id),
    CONSTRAINT uk_carts_user_id UNIQUE (user_id)
);

CREATE INDEX ix_carts_platform_voucher_id ON carts (platform_voucher_id);

-- The Shop voucher applied to one Shop's items: at most one per Shop.
CREATE TABLE cart_shop_vouchers
(
    id         uuid        NOT NULL,
    cart_id    uuid        NOT NULL,
    shop_id    uuid        NOT NULL,
    voucher_id uuid        NOT NULL,
    created_at timestamptz NOT NULL,
    updated_at timestamptz NOT NULL,
    CONSTRAINT pk_cart_shop_vouchers_id PRIMARY KEY (id),
    CONSTRAINT fk_cart_shop_vouchers_cart_id FOREIGN KEY (cart_id) REFERENCES carts (id),
    CONSTRAINT fk_cart_shop_vouchers_shop_id FOREIGN KEY (shop_id) REFERENCES shops (id),
    CONSTRAINT fk_cart_shop_vouchers_voucher_id FOREIGN KEY (voucher_id) REFERENCES vouchers (id),
    CONSTRAINT uk_cart_shop_vouchers_cart_id_shop_id UNIQUE (cart_id, shop_id)
);

CREATE INDEX ix_cart_shop_vouchers_shop_id ON cart_shop_vouchers (shop_id);
CREATE INDEX ix_cart_shop_vouchers_voucher_id ON cart_shop_vouchers (voucher_id);
