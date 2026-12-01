-- Images (CONTEXT.md: Image): one row per upload slot, PENDING until the owner Confirms it. A rejected or abandoned
-- PENDING Image is deleted, so there is no other state. owner_id is a plain uuid: media never reads another schema.
-- Expand-only: a new schema and table.
CREATE SCHEMA media;

CREATE TABLE media.images
(
    id           uuid         NOT NULL,
    owner_id     uuid         NOT NULL,
    status       varchar(16)  NOT NULL,
    content_type varchar(16)  NOT NULL,
    size_bytes   integer      NOT NULL,
    width        integer,
    height       integer,
    confirmed_at timestamptz,
    created_at   timestamptz  NOT NULL,
    updated_at   timestamptz  NOT NULL,
    created_by   uuid,
    updated_by   uuid,
    version      bigint       NOT NULL,
    CONSTRAINT pk_images_id PRIMARY KEY (id),
    CONSTRAINT ck_images_status CHECK (status IN ('PENDING', 'CONFIRMED')),
    CONSTRAINT ck_images_content_type CHECK (content_type IN ('image/jpeg', 'image/png', 'image/webp')),
    CONSTRAINT ck_images_size_bytes CHECK (size_bytes BETWEEN 1 AND 5242880)
);

-- The PENDING cap and "is this Image usable by this owner".
CREATE INDEX ix_images_owner_id_status ON media.images (owner_id, status);
-- The job that discards stale PENDING Images.
CREATE INDEX ix_images_status_created_at ON media.images (status, created_at);
