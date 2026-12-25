-- Serves sort=ratingDesc: rating descending with unrated Products last, then newest first.
CREATE INDEX ix_storefront_products_status_rating_first_published_at_id
    ON storefront_products (status, rating DESC NULLS LAST, first_published_at DESC, id DESC);
