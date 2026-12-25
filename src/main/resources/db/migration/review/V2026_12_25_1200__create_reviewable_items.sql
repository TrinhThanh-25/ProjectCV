-- An Order item of a completed Order that its Buyer may review, recorded from order's OrderCompletedEvent
-- (CONTEXT.md: Review window). `id` is the Order item's ID, so a repeated event is an ON CONFLICT DO NOTHING. The other
-- columns are the copy the Pending review list shows. They have no foreign keys: events carry them, and review never
-- reads order or catalog. window_ends_at is fixed when the row is written. Rows are never deleted.
CREATE TABLE reviewable_items
(
    id             uuid         NOT NULL,
    order_id       uuid         NOT NULL,
    buyer_id       uuid         NOT NULL,
    shop_id        uuid         NOT NULL,
    product_id     uuid         NOT NULL,
    variant_id     uuid         NOT NULL,
    product_name   varchar(200) NOT NULL,
    option_values  text[]       NOT NULL,
    image_id       uuid,
    completed_at   timestamptz  NOT NULL,
    window_ends_at timestamptz  NOT NULL,
    created_at     timestamptz  NOT NULL,
    updated_at     timestamptz  NOT NULL,
    CONSTRAINT pk_reviewable_items_id PRIMARY KEY (id)
);

CREATE INDEX ix_reviewable_items_buyer_id_window_ends_at_id ON reviewable_items (buyer_id, window_ends_at, id);
