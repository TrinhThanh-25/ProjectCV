-- storefront's own copy of what Buyers see, fed by catalog and shop events (ADR-0014). Rows arrive in any order, so
-- there is no foreign key to another module's table; the child tables cascade from their parent inside storefront.
-- `version` is the source row's version, never a JPA @Version: an older or repeated snapshot is ignored by the upsert's
-- WHERE (ADR-0029). Rows are never deleted: an archived Product stays, hidden.
CREATE TABLE storefront_products
(
    id                 uuid           NOT NULL,
    shop_id            uuid           NOT NULL,
    version            bigint         NOT NULL,
    status             varchar(20)    NOT NULL,
    slug               varchar(110)   NOT NULL,
    name               varchar(200)   NOT NULL,
    description        varchar(5000),
    category_path      uuid[]         NOT NULL,
    image_ids          uuid[]         NOT NULL,
    first_published_at timestamptz,
    min_price          numeric(19, 2),
    max_price          numeric(19, 2),
    price_currency     char(3),
    created_at         timestamptz    NOT NULL,
    updated_at         timestamptz    NOT NULL,
    CONSTRAINT pk_storefront_products_id PRIMARY KEY (id),
    CONSTRAINT uk_storefront_products_slug UNIQUE (slug),
    CONSTRAINT ck_storefront_products_status CHECK (status IN ('ACTIVE', 'HIDDEN', 'ARCHIVED'))
);

CREATE INDEX ix_storefront_products_status_first_published_at_id ON storefront_products (status, first_published_at DESC, id DESC);
CREATE INDEX ix_storefront_products_status_min_price_id ON storefront_products (status, min_price, id);
CREATE INDEX ix_storefront_products_category_path ON storefront_products USING gin (category_path);
CREATE INDEX ix_storefront_products_shop_id_status ON storefront_products (shop_id, status);

CREATE TABLE storefront_product_options
(
    id         uuid         NOT NULL,
    product_id uuid         NOT NULL,
    position   int          NOT NULL,
    name       varchar(30)  NOT NULL,
    created_at timestamptz  NOT NULL,
    updated_at timestamptz  NOT NULL,
    CONSTRAINT pk_storefront_product_options_id PRIMARY KEY (id),
    CONSTRAINT fk_storefront_product_options_product_id FOREIGN KEY (product_id) REFERENCES storefront_products (id) ON DELETE CASCADE
);

CREATE INDEX ix_storefront_product_options_product_id ON storefront_product_options (product_id);

CREATE TABLE storefront_product_option_values
(
    id         uuid         NOT NULL,
    option_id  uuid         NOT NULL,
    position   int          NOT NULL,
    value      varchar(50)  NOT NULL,
    created_at timestamptz  NOT NULL,
    updated_at timestamptz  NOT NULL,
    CONSTRAINT pk_storefront_product_option_values_id PRIMARY KEY (id),
    CONSTRAINT fk_storefront_product_option_values_option_id FOREIGN KEY (option_id) REFERENCES storefront_product_options (id) ON DELETE CASCADE
);

CREATE INDEX ix_storefront_product_option_values_option_id ON storefront_product_option_values (option_id);

CREATE TABLE storefront_variants
(
    id               uuid           NOT NULL,
    product_id       uuid           NOT NULL,
    position         int            NOT NULL,
    price_amount     numeric(19, 2) NOT NULL,
    price_currency   char(3)        NOT NULL,
    image_id         uuid,
    option_value_ids uuid[]         NOT NULL,
    created_at       timestamptz    NOT NULL,
    updated_at       timestamptz    NOT NULL,
    CONSTRAINT pk_storefront_variants_id PRIMARY KEY (id),
    CONSTRAINT fk_storefront_variants_product_id FOREIGN KEY (product_id) REFERENCES storefront_products (id) ON DELETE CASCADE
);

CREATE INDEX ix_storefront_variants_product_id ON storefront_variants (product_id);

CREATE TABLE storefront_shops
(
    id              uuid          NOT NULL,
    version         bigint        NOT NULL,
    slug            varchar(110)  NOT NULL,
    name            varchar(100)  NOT NULL,
    description     varchar(2000),
    address_line    varchar(255)  NOT NULL,
    logo_image_id   uuid,
    banner_image_id uuid,
    status          varchar(20)   NOT NULL,
    joined_at       timestamptz   NOT NULL,
    created_at      timestamptz   NOT NULL,
    updated_at      timestamptz   NOT NULL,
    CONSTRAINT pk_storefront_shops_id PRIMARY KEY (id),
    CONSTRAINT uk_storefront_shops_slug UNIQUE (slug),
    CONSTRAINT ck_storefront_shops_status CHECK (status IN ('ACTIVE', 'INACTIVE'))
);
