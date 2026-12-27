-- A Seller's Shop (CONTEXT.md: Shop). One per owner. logo_image_id and banner_image_id have no foreign key, like
-- users.avatar_image_id. Expand-only: nothing else reads the table.
CREATE TABLE shops
(
    id              uuid         NOT NULL,
    owner_id        uuid         NOT NULL,
    name            varchar(100) NOT NULL,
    slug            varchar(110) NOT NULL,
    description     varchar(2000),
    address_line    varchar(255) NOT NULL,
    logo_image_id   uuid,
    banner_image_id uuid,
    status          varchar(20)  NOT NULL,
    created_at      timestamptz  NOT NULL,
    updated_at      timestamptz  NOT NULL,
    created_by      uuid,
    updated_by      uuid,
    version         bigint       NOT NULL,
    CONSTRAINT pk_shops_id PRIMARY KEY (id),
    CONSTRAINT uk_shops_owner_id UNIQUE (owner_id),
    CONSTRAINT uk_shops_slug UNIQUE (slug),
    CONSTRAINT fk_shops_owner_id FOREIGN KEY (owner_id) REFERENCES users (id),
    CONSTRAINT ck_shops_status CHECK (status IN ('ACTIVE', 'INACTIVE'))
);

CREATE UNIQUE INDEX uk_shops_lower_name ON shops (lower(name));
