-- A User's Wishlist: the Products they saved (CONTEXT.md: Wishlist). Each item is its own aggregate root. created_at is
-- when it was saved. Items are hard-deleted when removed. user_id and product_id have foreign keys with no cascade.
CREATE TABLE wishlist_items
(
    id         uuid        NOT NULL,
    user_id    uuid        NOT NULL,
    product_id uuid        NOT NULL,
    created_at timestamptz NOT NULL,
    updated_at timestamptz NOT NULL,
    created_by uuid,
    updated_by uuid,
    version    bigint      NOT NULL,
    CONSTRAINT pk_wishlist_items_id PRIMARY KEY (id),
    CONSTRAINT fk_wishlist_items_user_id FOREIGN KEY (user_id) REFERENCES users (id),
    CONSTRAINT fk_wishlist_items_product_id FOREIGN KEY (product_id) REFERENCES products (id),
    CONSTRAINT uk_wishlist_items_user_id_product_id UNIQUE (user_id, product_id)
);

CREATE INDEX ix_wishlist_items_user_id_created_at_id ON wishlist_items (user_id, created_at DESC, id DESC);
CREATE INDEX ix_wishlist_items_product_id ON wishlist_items (product_id);
