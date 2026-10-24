-- Preserve full crawler descriptions and review comments.
ALTER TABLE products ALTER COLUMN description TYPE TEXT;
ALTER TABLE reviews ALTER COLUMN comment TYPE TEXT;

-- Image occurrences are identified by display_order, even when content repeats.
ALTER TABLE product_images DROP CONSTRAINT uq_product_images_upload;
ALTER TABLE review_images DROP CONSTRAINT uq_review_images_upload;
