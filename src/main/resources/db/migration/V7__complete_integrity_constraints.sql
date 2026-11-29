-- Add missing database defenses for existing entity/domain rules.
-- NOT VALID preserves historical rows; new inserts/updates are checked immediately.
-- Existing rows require a separate audit before VALIDATE CONSTRAINT is applied.
ALTER TABLE order_items
    ADD CONSTRAINT ck_order_items_line_total_matches_price
    CHECK (line_total = unit_price_snapshot * quantity) NOT VALID;

ALTER TABLE orders
    ADD CONSTRAINT ck_orders_totals_consistent
    CHECK (
        discount_total <= merchandise_total
        AND payable_total >= shipping_fee
        AND payable_total <= merchandise_total - discount_total + shipping_fee
    ) NOT VALID;

ALTER TABLE payments
    ADD CONSTRAINT ck_payments_success_paid_at
    CHECK (payment_status <> 'SUCCESS' OR paid_at IS NOT NULL) NOT VALID;

ALTER TABLE image_upload
    ADD CONSTRAINT ck_image_upload_status
    CHECK (status IN ('PENDING', 'COMPLETED', 'EXPIRED')) NOT VALID,
    ADD CONSTRAINT ck_image_upload_lifetime
    CHECK (expires_at > created_at) NOT VALID,
    ADD CONSTRAINT ck_image_upload_staging_key_not_blank
    CHECK (BTRIM(staging_key) <> '') NOT VALID,
    ADD CONSTRAINT ck_image_upload_content_type_not_blank
    CHECK (BTRIM(content_type) <> '') NOT VALID,
    ADD CONSTRAINT ck_image_upload_completed_final_key
    CHECK (status <> 'COMPLETED' OR (final_key IS NOT NULL AND BTRIM(final_key) <> '')) NOT VALID;
