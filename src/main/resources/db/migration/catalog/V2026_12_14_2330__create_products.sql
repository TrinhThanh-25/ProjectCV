-- A Shop's Products and their ordered Images (CONTEXT.md: Product). product_images.image_id has no foreign key, like
-- users.avatar_image_id: the Images belong to media. The (product_id, image_id) uniqueness is deferred so replacing the
-- list in one transaction can reorder Images without a clash halfway.
CREATE TABLE products
(
    id                 uuid         NOT NULL,
    shop_id            uuid         NOT NULL,
    category_id        uuid         NOT NULL,
    name               varchar(200) NOT NULL,
    description        varchar(5000),
    status             varchar(20)  NOT NULL,
    first_published_at timestamptz,
    created_at         timestamptz  NOT NULL,
    updated_at         timestamptz  NOT NULL,
    created_by         uuid,
    updated_by         uuid,
    version            bigint       NOT NULL,
    CONSTRAINT pk_products_id PRIMARY KEY (id),
    CONSTRAINT fk_products_shop_id FOREIGN KEY (shop_id) REFERENCES shops (id),
    CONSTRAINT fk_products_category_id FOREIGN KEY (category_id) REFERENCES categories (id),
    CONSTRAINT ck_products_status CHECK (status IN ('ACTIVE', 'HIDDEN', 'ARCHIVED'))
);

CREATE INDEX ix_products_shop_id_created_at ON products (shop_id, created_at DESC);

CREATE TABLE product_images
(
    product_id uuid NOT NULL,
    image_id   uuid NOT NULL,
    position   int  NOT NULL,
    CONSTRAINT pk_product_images PRIMARY KEY (product_id, position),
    CONSTRAINT uk_product_images_product_id_image_id UNIQUE (product_id, image_id) DEFERRABLE INITIALLY DEFERRED,
    CONSTRAINT fk_product_images_product_id FOREIGN KEY (product_id) REFERENCES products (id) ON DELETE CASCADE
);
