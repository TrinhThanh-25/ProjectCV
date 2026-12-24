-- The Payment of one Checkout (CONTEXT.md: Payment), with one line per Order (ADR-0003, ADR-0004). checkout_id and
-- order_id have no foreign key: payment cannot depend on order. status and expires_at are MoMo's and stay null for COD.
-- Payments and their lines are never deleted (persistence.md#deletion).
CREATE TABLE payments
(
    id          uuid           NOT NULL,
    checkout_id uuid           NOT NULL,
    method      varchar(16)    NOT NULL,
    status      varchar(16),
    expires_at  timestamptz,
    amount      numeric(19, 2) NOT NULL,
    currency    char(3)        NOT NULL,
    created_at  timestamptz    NOT NULL,
    updated_at  timestamptz    NOT NULL,
    created_by  uuid,
    updated_by  uuid,
    version     bigint         NOT NULL,
    CONSTRAINT pk_payments_id PRIMARY KEY (id),
    CONSTRAINT uk_payments_checkout_id UNIQUE (checkout_id),
    CONSTRAINT ck_payments_method CHECK (method IN ('COD', 'MOMO')),
    CONSTRAINT ck_payments_status CHECK (status IN ('PENDING', 'PAID', 'EXPIRED')),
    CONSTRAINT ck_payments_amount CHECK (amount >= 0)
);

CREATE TABLE payment_lines
(
    id         uuid           NOT NULL,
    payment_id uuid           NOT NULL,
    order_id   uuid           NOT NULL,
    amount     numeric(19, 2) NOT NULL,
    currency   char(3)        NOT NULL,
    status     varchar(16)    NOT NULL,
    paid_at    timestamptz,
    created_at timestamptz    NOT NULL,
    updated_at timestamptz    NOT NULL,
    CONSTRAINT pk_payment_lines_id PRIMARY KEY (id),
    CONSTRAINT fk_payment_lines_payment_id FOREIGN KEY (payment_id) REFERENCES payments (id),
    CONSTRAINT uk_payment_lines_order_id UNIQUE (order_id),
    CONSTRAINT ck_payment_lines_amount CHECK (amount >= 0),
    CONSTRAINT ck_payment_lines_status CHECK (status IN ('UNPAID', 'PAID', 'VOIDED', 'REFUND_PENDING', 'REFUNDED',
                                                         'REFUND_FAILED'))
);

CREATE INDEX ix_payment_lines_payment_id ON payment_lines (payment_id);
