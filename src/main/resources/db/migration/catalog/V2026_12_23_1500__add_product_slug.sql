-- A Product's Slug, its readable public address (CONTEXT.md: Slug). Existing rows get their ID, which is unique.
ALTER TABLE products ADD COLUMN slug varchar(110);
UPDATE products SET slug = id::text;
ALTER TABLE products ALTER COLUMN slug SET NOT NULL;
ALTER TABLE products ADD CONSTRAINT uk_products_slug UNIQUE (slug);
