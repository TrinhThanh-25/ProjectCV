-- A Product's Options, their values and its Variants (CONTEXT.md: Option / Option value, Variant). variants.shop_id is
-- copied from the Product so the SKU is unique per Shop in one index. combination_key is the Variant's option value
-- IDs, sorted and joined with ',' (empty for a Product with no Options). variants.image_id has no foreign key: Images
-- belong to media.
CREATE TABLE product_options
(
    id         uuid        NOT NULL,
    product_id uuid        NOT NULL,
    name       varchar(30) NOT NULL,
    position   int         NOT NULL,
    CONSTRAINT pk_product_options_id PRIMARY KEY (id),
    CONSTRAINT fk_product_options_product_id FOREIGN KEY (product_id) REFERENCES products (id)
);

CREATE UNIQUE INDEX uk_product_options_product_id_lower_name ON product_options (product_id, lower(name));

CREATE TABLE product_option_values
(
    id        uuid        NOT NULL,
    option_id uuid        NOT NULL,
    value     varchar(50) NOT NULL,
    position  int         NOT NULL,
    CONSTRAINT pk_product_option_values_id PRIMARY KEY (id),
    CONSTRAINT fk_product_option_values_option_id FOREIGN KEY (option_id) REFERENCES product_options (id) ON DELETE CASCADE
);

CREATE UNIQUE INDEX uk_product_option_values_option_id_lower_value ON product_option_values (option_id, lower(value));

CREATE TABLE variants
(
    id              uuid          NOT NULL,
    product_id      uuid          NOT NULL,
    shop_id         uuid          NOT NULL,
    sku             varchar(64)   NOT NULL,
    price_amount    numeric(19, 2) NOT NULL,
    price_currency  char(3)       NOT NULL,
    image_id        uuid,
    combination_key varchar(200)  NOT NULL,
    created_at      timestamptz   NOT NULL,
    updated_at      timestamptz   NOT NULL,
    created_by      uuid,
    updated_by      uuid,
    version         bigint        NOT NULL,
    CONSTRAINT pk_variants_id PRIMARY KEY (id),
    CONSTRAINT fk_variants_product_id FOREIGN KEY (product_id) REFERENCES products (id),
    CONSTRAINT fk_variants_shop_id FOREIGN KEY (shop_id) REFERENCES shops (id),
    CONSTRAINT ck_variants_price_amount CHECK (price_amount > 0),
    CONSTRAINT ck_variants_price_currency CHECK (price_currency = 'VND'),
    CONSTRAINT uk_variants_product_id_combination_key UNIQUE (product_id, combination_key)
);

CREATE UNIQUE INDEX uk_variants_shop_id_lower_sku ON variants (shop_id, lower(sku));

CREATE TABLE variant_option_values
(
    variant_id      uuid NOT NULL,
    option_value_id uuid NOT NULL,
    CONSTRAINT pk_variant_option_values PRIMARY KEY (variant_id, option_value_id),
    CONSTRAINT fk_variant_option_values_variant_id FOREIGN KEY (variant_id) REFERENCES variants (id) ON DELETE CASCADE,
    CONSTRAINT fk_variant_option_values_option_value_id FOREIGN KEY (option_value_id) REFERENCES product_option_values (id) ON DELETE RESTRICT
);

CREATE INDEX ix_variant_option_values_option_value_id ON variant_option_values (option_value_id);
