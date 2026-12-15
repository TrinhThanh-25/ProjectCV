-- persistence.md: index the products.category_id foreign key; product_options is an aggregate root (auditing columns
-- and version) and product_option_values is its child (created_at, updated_at). Existing rows take the migration time.
CREATE INDEX ix_products_category_id ON products (category_id);

ALTER TABLE product_options
    ADD COLUMN created_at timestamptz NOT NULL DEFAULT now(),
    ADD COLUMN updated_at timestamptz NOT NULL DEFAULT now(),
    ADD COLUMN created_by uuid,
    ADD COLUMN updated_by uuid,
    ADD COLUMN version    bigint      NOT NULL DEFAULT 0;

ALTER TABLE product_options
    ALTER COLUMN created_at DROP DEFAULT,
    ALTER COLUMN updated_at DROP DEFAULT,
    ALTER COLUMN version DROP DEFAULT;

ALTER TABLE product_option_values
    ADD COLUMN created_at timestamptz NOT NULL DEFAULT now(),
    ADD COLUMN updated_at timestamptz NOT NULL DEFAULT now();

ALTER TABLE product_option_values
    ALTER COLUMN created_at DROP DEFAULT,
    ALTER COLUMN updated_at DROP DEFAULT;
