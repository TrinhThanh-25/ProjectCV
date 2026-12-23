-- storefront's copy of each Variant's available quantity, fed by inventory events. No foreign key: a stock snapshot may
-- arrive before its Product's. `version` is the stocks row's version (ADR-0029).
CREATE TABLE storefront_stocks
(
    variant_id uuid        NOT NULL,
    version    bigint      NOT NULL,
    available  int         NOT NULL,
    created_at timestamptz NOT NULL,
    updated_at timestamptz NOT NULL,
    CONSTRAINT pk_storefront_stocks_variant_id PRIMARY KEY (variant_id),
    CONSTRAINT ck_storefront_stocks_available CHECK (available >= 0)
);
