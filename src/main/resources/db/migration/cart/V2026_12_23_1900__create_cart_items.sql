-- A User's Cart items (CONTEXT.md: Cart item). Each item is its own aggregate root: there is no carts row. created_at is
-- when the item was added. variant_id has a foreign key to variants with no cascade, like user_id to users.
CREATE TABLE cart_items
(
    id         uuid        NOT NULL,
    user_id    uuid        NOT NULL,
    variant_id uuid        NOT NULL,
    quantity   integer     NOT NULL,
    selected   boolean     NOT NULL,
    created_at timestamptz NOT NULL,
    updated_at timestamptz NOT NULL,
    created_by uuid,
    updated_by uuid,
    version    bigint      NOT NULL,
    CONSTRAINT pk_cart_items_id PRIMARY KEY (id),
    CONSTRAINT fk_cart_items_user_id FOREIGN KEY (user_id) REFERENCES users (id),
    CONSTRAINT fk_cart_items_variant_id FOREIGN KEY (variant_id) REFERENCES variants (id),
    CONSTRAINT ck_cart_items_quantity CHECK (quantity > 0),
    CONSTRAINT uk_cart_items_user_id_variant_id UNIQUE (user_id, variant_id)
);

CREATE INDEX ix_cart_items_variant_id ON cart_items (variant_id);
