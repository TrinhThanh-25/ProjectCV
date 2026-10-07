ALTER TABLE users
    ADD COLUMN profile_image_url varchar(2048);

ALTER TABLE shops
    ADD COLUMN profile_image_url varchar(2048);

ALTER TABLE categories
    ADD COLUMN image_url varchar(2048);

ALTER TABLE product_variants
    ADD COLUMN image_url varchar(2048);

ALTER TABLE order_items
    ADD COLUMN image_url_snapshot varchar(2048);

CREATE TABLE product_images (
    product_id bigint NOT NULL,
    display_order integer NOT NULL,
    image_url varchar(2048) NOT NULL,
    PRIMARY KEY (product_id, display_order),
    CONSTRAINT fk_product_images_product_id
        FOREIGN KEY (product_id) REFERENCES products(id)
);

CREATE TABLE review_images (
    review_id bigint NOT NULL,
    display_order integer NOT NULL,
    image_url varchar(2048) NOT NULL,
    PRIMARY KEY (review_id, display_order),
    CONSTRAINT fk_review_images_review_id
        FOREIGN KEY (review_id) REFERENCES reviews(id)
);
