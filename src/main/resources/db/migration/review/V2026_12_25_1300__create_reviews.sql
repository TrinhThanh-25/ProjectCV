-- A Buyer's Review of one Order item (CONTEXT.md: Review). order_item_id is unique: an Order item is reviewed once,
-- and the loser of two parallel creates fails on it. product_id and shop_id are copied from the reviewable Order item.
-- reviewer_name and reviewer_avatar_image_id are the Buyer's Profile when the review was written or last edited.
-- image_count mirrors review_images so a "with photos" filter needs no join. Rows are never deleted.
CREATE TABLE reviews
(
    id                       uuid          NOT NULL,
    order_item_id            uuid          NOT NULL,
    buyer_id                 uuid          NOT NULL,
    product_id               uuid          NOT NULL,
    shop_id                  uuid          NOT NULL,
    rating                   smallint      NOT NULL,
    comment                  varchar(2000),
    image_count              smallint      NOT NULL,
    reviewer_name            varchar(100)  NOT NULL,
    reviewer_avatar_image_id uuid,
    created_at               timestamptz   NOT NULL,
    updated_at               timestamptz   NOT NULL,
    created_by               uuid,
    updated_by               uuid,
    version                  bigint        NOT NULL,
    CONSTRAINT pk_reviews_id PRIMARY KEY (id),
    CONSTRAINT fk_reviews_order_item_id FOREIGN KEY (order_item_id) REFERENCES reviewable_items (id),
    CONSTRAINT uk_reviews_order_item_id UNIQUE (order_item_id),
    CONSTRAINT ck_reviews_rating CHECK (rating BETWEEN 1 AND 5),
    CONSTRAINT ck_reviews_image_count CHECK (image_count BETWEEN 0 AND 10)
);

CREATE INDEX ix_reviews_product_id_created_at_id ON reviews (product_id, created_at DESC, id DESC);
CREATE INDEX ix_reviews_product_id_rating_created_at_id ON reviews (product_id, rating, created_at DESC, id DESC);
CREATE INDEX ix_reviews_buyer_id_created_at_id ON reviews (buyer_id, created_at DESC, id DESC);

-- The photos of a Review, in order. A child row of reviews.
CREATE TABLE review_images
(
    review_id  uuid        NOT NULL,
    position   smallint    NOT NULL,
    image_id   uuid        NOT NULL,
    created_at timestamptz NOT NULL,
    updated_at timestamptz NOT NULL,
    CONSTRAINT pk_review_images_review_id_position PRIMARY KEY (review_id, position),
    CONSTRAINT fk_review_images_review_id FOREIGN KEY (review_id) REFERENCES reviews (id),
    CONSTRAINT uk_review_images_review_id_image_id UNIQUE (review_id, image_id)
);

-- One row per reviewed Product, kept by one upsert per change. id is the Product's ID. version orders the snapshots the
-- ProductRatingChangedEvent carries. Rows are never deleted.
CREATE TABLE product_rating_stats
(
    id           uuid        NOT NULL,
    shop_id      uuid        NOT NULL,
    rating_sum   bigint      NOT NULL,
    rating_count bigint      NOT NULL,
    stars_1      bigint      NOT NULL,
    stars_2      bigint      NOT NULL,
    stars_3      bigint      NOT NULL,
    stars_4      bigint      NOT NULL,
    stars_5      bigint      NOT NULL,
    version      bigint      NOT NULL,
    created_at   timestamptz NOT NULL,
    updated_at   timestamptz NOT NULL,
    CONSTRAINT pk_product_rating_stats_id PRIMARY KEY (id),
    CONSTRAINT ck_product_rating_stats_counts CHECK (
        stars_1 >= 0 AND stars_2 >= 0 AND stars_3 >= 0 AND stars_4 >= 0 AND stars_5 >= 0
        AND rating_sum >= 0 AND rating_count = stars_1 + stars_2 + stars_3 + stars_4 + stars_5)
);
