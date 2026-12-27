-- A User's Follow of a Shop (CONTEXT.md: Follow). One row per (User, Shop) pair, never deleted: unfollowing sets
-- status to UNFOLLOWED, and every flip adds 1 to version, which orders the snapshots events carry (draft ADR: Follows
-- are kept as a status). followed_at is when the User last started following. user_id and shop_id have foreign keys
-- with no cascade.
CREATE TABLE shop_follows
(
    id          uuid        NOT NULL,
    user_id     uuid        NOT NULL,
    shop_id     uuid        NOT NULL,
    status      varchar(20) NOT NULL,
    followed_at timestamptz NOT NULL,
    created_at  timestamptz NOT NULL,
    updated_at  timestamptz NOT NULL,
    created_by  uuid,
    updated_by  uuid,
    version     bigint      NOT NULL,
    CONSTRAINT pk_shop_follows_id PRIMARY KEY (id),
    CONSTRAINT fk_shop_follows_user_id FOREIGN KEY (user_id) REFERENCES users (id),
    CONSTRAINT fk_shop_follows_shop_id FOREIGN KEY (shop_id) REFERENCES shops (id),
    CONSTRAINT uk_shop_follows_user_id_shop_id UNIQUE (user_id, shop_id),
    CONSTRAINT ck_shop_follows_status CHECK (status IN ('FOLLOWING', 'UNFOLLOWED'))
);

CREATE INDEX ix_shop_follows_user_id_followed_at ON shop_follows (user_id, followed_at DESC, shop_id DESC);
