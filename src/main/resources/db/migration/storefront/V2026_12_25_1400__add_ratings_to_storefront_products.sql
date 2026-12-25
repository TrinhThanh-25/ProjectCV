-- The Product's rating totals, fed by review's ProductRatingChangedEvent. `rating_version` is review's statistics
-- version, whose first snapshot is 0, so -1 means none yet (ADR-0029). `rating` is the rounded mean, null with no reviews.
ALTER TABLE storefront_products
    ADD COLUMN rating_sum     bigint       NOT NULL DEFAULT 0,
    ADD COLUMN rating_count   bigint       NOT NULL DEFAULT 0,
    ADD COLUMN rating         numeric(2, 1),
    ADD COLUMN rating_version bigint       NOT NULL DEFAULT -1;
