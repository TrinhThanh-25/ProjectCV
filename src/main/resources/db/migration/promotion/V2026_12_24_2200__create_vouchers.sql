-- A Voucher (CONTEXT.md: Voucher): a Platform voucher (kind PLATFORM, global or code-only) or a Shop voucher (kind SHOP).
-- shop_id has no foreign key, like other cross-module IDs. Amounts are in whole dong; discount_value is a percentage
-- when discount_type is PERCENTAGE. used_count is changed only by guarded UPDATEs (concurrency.md).
CREATE TABLE vouchers
(
    id            uuid          NOT NULL,
    kind          varchar(20)   NOT NULL,
    shop_id       uuid,
    platform_kind varchar(20),
    code          varchar(20)   NOT NULL,
    title         varchar(100)  NOT NULL,
    discount_type varchar(20)   NOT NULL,
    discount_value numeric(19, 2) NOT NULL,
    min_spend     numeric(19, 2) NOT NULL,
    max_discount  numeric(19, 2),
    usage_limit   integer,
    used_count    integer       NOT NULL,
    currency      char(3)       NOT NULL,
    valid_from    timestamptz   NOT NULL,
    valid_until   timestamptz   NOT NULL,
    deactivated_at timestamptz,
    created_at    timestamptz   NOT NULL,
    updated_at    timestamptz   NOT NULL,
    created_by    uuid,
    updated_by    uuid,
    version       bigint        NOT NULL,
    CONSTRAINT pk_vouchers_id PRIMARY KEY (id),
    CONSTRAINT ck_vouchers_kind CHECK (kind IN ('PLATFORM', 'SHOP')),
    CONSTRAINT ck_vouchers_platform_kind CHECK (platform_kind IN ('GLOBAL', 'CODE_ONLY')),
    CONSTRAINT ck_vouchers_scope CHECK ((kind = 'SHOP') = (shop_id IS NOT NULL)
        AND (kind = 'PLATFORM') = (platform_kind IS NOT NULL)),
    CONSTRAINT ck_vouchers_discount_type CHECK (discount_type IN ('FIXED_AMOUNT', 'PERCENTAGE')),
    CONSTRAINT ck_vouchers_discount_value CHECK (discount_value > 0
        AND (discount_type <> 'PERCENTAGE' OR discount_value <= 100)),
    CONSTRAINT ck_vouchers_min_spend CHECK (min_spend >= 0),
    CONSTRAINT ck_vouchers_max_discount CHECK (max_discount IS NULL OR max_discount > 0),
    CONSTRAINT ck_vouchers_usage_limit CHECK (usage_limit IS NULL OR usage_limit >= 1),
    CONSTRAINT ck_vouchers_used_count CHECK (used_count >= 0 AND (usage_limit IS NULL OR used_count <= usage_limit)),
    CONSTRAINT ck_vouchers_window CHECK (valid_until > valid_from)
);

CREATE UNIQUE INDEX uk_vouchers_platform_code ON vouchers (code) WHERE kind = 'PLATFORM';
CREATE UNIQUE INDEX uk_vouchers_shop_code ON vouchers (shop_id, code) WHERE kind = 'SHOP';
CREATE INDEX ix_vouchers_kind_valid_until ON vouchers (kind, platform_kind, valid_until);
CREATE INDEX ix_vouchers_shop_id_valid_until ON vouchers (shop_id, valid_until);
