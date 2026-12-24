-- Stock held for an Order (CONTEXT.md: Reservation). order_id has no foreign key: inventory cannot depend on order.
-- A row is never deleted: releasing or committing changes its status (persistence.md#deletion).
CREATE TABLE reservations
(
    id         uuid        NOT NULL,
    order_id   uuid        NOT NULL,
    variant_id uuid        NOT NULL,
    quantity   integer     NOT NULL,
    status     varchar(16) NOT NULL,
    created_at timestamptz NOT NULL,
    updated_at timestamptz NOT NULL,
    CONSTRAINT pk_reservations_id PRIMARY KEY (id),
    CONSTRAINT uk_reservations_order_id_variant_id UNIQUE (order_id, variant_id),
    CONSTRAINT ck_reservations_quantity CHECK (quantity > 0),
    CONSTRAINT ck_reservations_status CHECK (status IN ('ACTIVE', 'RELEASED', 'COMMITTED'))
);
