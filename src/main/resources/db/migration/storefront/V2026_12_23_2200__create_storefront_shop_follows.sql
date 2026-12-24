-- storefront's copy of who follows which Shop, fed by engagement's FollowChangedEvent. Snapshots arrive in any order, so
-- there is no foreign key to another module's table, and `version` is the source row's version: an older or repeated
-- snapshot is ignored by the upsert's WHERE (ADR-0029). Rows are never deleted: an unfollow sets `following` to false.
CREATE TABLE storefront_shop_follows
(
    user_id    uuid        NOT NULL,
    shop_id    uuid        NOT NULL,
    version    bigint      NOT NULL,
    following  boolean     NOT NULL,
    created_at timestamptz NOT NULL,
    updated_at timestamptz NOT NULL,
    CONSTRAINT pk_storefront_shop_follows_user_id_shop_id PRIMARY KEY (user_id, shop_id)
);

CREATE INDEX ix_storefront_shop_follows_shop_id_following ON storefront_shop_follows (shop_id) WHERE following;
