-- Checkouts, their per-Shop Orders and the Order items (CONTEXT.md: Checkout, Order, Order item; ADR-0003). An Order
-- copies the Address and each item as they were at checkout, so order_items has no foreign key to the Variant, Product
-- or Image. Every amount of a row shares its currency column. None of these rows is ever deleted (persistence.md).
CREATE TABLE checkouts
(
    id         uuid        NOT NULL,
    buyer_id   uuid        NOT NULL,
    placed_at  timestamptz NOT NULL,
    created_at timestamptz NOT NULL,
    updated_at timestamptz NOT NULL,
    created_by uuid,
    updated_by uuid,
    version    bigint      NOT NULL,
    CONSTRAINT pk_checkouts_id PRIMARY KEY (id),
    CONSTRAINT fk_checkouts_buyer_id FOREIGN KEY (buyer_id) REFERENCES users (id)
);

CREATE INDEX ix_checkouts_buyer_id ON checkouts (buyer_id);

-- The step times, the Cancellation and the Shipping columns are written by the transitions. cancel_note and the
-- carrier and tracking number have the request DTOs' limits (500 and 100).
CREATE TABLE orders
(
    id                uuid           NOT NULL,
    checkout_id       uuid           NOT NULL,
    shop_id           uuid           NOT NULL,
    buyer_id          uuid           NOT NULL,
    status            varchar(32)    NOT NULL,
    merchandise_total numeric(19, 2) NOT NULL,
    shipping_fee      numeric(19, 2) NOT NULL,
    payable_total     numeric(19, 2) NOT NULL,
    currency          char(3)        NOT NULL,
    recipient_name    varchar(100)   NOT NULL,
    recipient_phone   varchar(10)    NOT NULL,
    address_line      varchar(255)   NOT NULL,
    placed_at         timestamptz    NOT NULL,
    confirmed_at      timestamptz,
    shipped_at        timestamptz,
    completed_at      timestamptz,
    cancelled_at      timestamptz,
    cancelled_by      varchar(16),
    cancel_reason     varchar(32),
    cancel_note       varchar(500),
    carrier_name      varchar(100),
    tracking_number   varchar(100),
    created_at        timestamptz    NOT NULL,
    updated_at        timestamptz    NOT NULL,
    created_by        uuid,
    updated_by        uuid,
    version           bigint         NOT NULL,
    CONSTRAINT pk_orders_id PRIMARY KEY (id),
    CONSTRAINT fk_orders_checkout_id FOREIGN KEY (checkout_id) REFERENCES checkouts (id),
    CONSTRAINT fk_orders_shop_id FOREIGN KEY (shop_id) REFERENCES shops (id),
    CONSTRAINT fk_orders_buyer_id FOREIGN KEY (buyer_id) REFERENCES users (id),
    CONSTRAINT uk_orders_checkout_id_shop_id UNIQUE (checkout_id, shop_id),
    CONSTRAINT ck_orders_status CHECK (status IN ('AWAITING_PAYMENT', 'AWAITING_CONFIRMATION', 'CONFIRMED', 'SHIPPED',
                                                  'COMPLETED', 'CANCELLED', 'EXPIRED')),
    CONSTRAINT ck_orders_cancelled_by CHECK (cancelled_by IN ('BUYER', 'SELLER')),
    CONSTRAINT ck_orders_cancel_reason CHECK (cancel_reason IN ('CHANGED_MIND', 'ORDERED_BY_MISTAKE', 'FOUND_CHEAPER',
                                                                'OUT_OF_STOCK', 'CANNOT_SHIP_TO_ADDRESS',
                                                                'BUYER_REQUEST', 'OTHER')),
    CONSTRAINT ck_orders_merchandise_total CHECK (merchandise_total >= 0),
    CONSTRAINT ck_orders_shipping_fee CHECK (shipping_fee >= 0),
    CONSTRAINT ck_orders_payable_total CHECK (payable_total >= 0 AND payable_total = merchandise_total + shipping_fee)
);

-- The Buyer's list, the Seller's list (each newest first) and auto-completion's scan.
CREATE INDEX ix_orders_buyer_id_placed_at_id ON orders (buyer_id, placed_at DESC, id DESC);
CREATE INDEX ix_orders_shop_id_placed_at_id ON orders (shop_id, placed_at DESC, id DESC);
CREATE INDEX ix_orders_status_shipped_at ON orders (status, shipped_at);

CREATE TABLE order_items
(
    id            uuid           NOT NULL,
    order_id      uuid           NOT NULL,
    variant_id    uuid           NOT NULL,
    product_id    uuid           NOT NULL,
    product_name  varchar(200)   NOT NULL,
    option_values text[]         NOT NULL,
    image_id      uuid,
    unit_price    numeric(19, 2) NOT NULL,
    quantity      integer        NOT NULL,
    line_total    numeric(19, 2) NOT NULL,
    currency      char(3)        NOT NULL,
    created_at    timestamptz    NOT NULL,
    updated_at    timestamptz    NOT NULL,
    CONSTRAINT pk_order_items_id PRIMARY KEY (id),
    CONSTRAINT fk_order_items_order_id FOREIGN KEY (order_id) REFERENCES orders (id),
    CONSTRAINT ck_order_items_quantity CHECK (quantity > 0),
    CONSTRAINT ck_order_items_unit_price CHECK (unit_price >= 0),
    CONSTRAINT ck_order_items_line_total CHECK (line_total >= 0 AND line_total = unit_price * quantity)
);

CREATE INDEX ix_order_items_order_id ON order_items (order_id);
