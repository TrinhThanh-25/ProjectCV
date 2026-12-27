-- Stock per Variant (CONTEXT.md: Stock). variant_id has no foreign key: inventory cannot depend on catalog, which owns
-- the Variants. On-hand quantity is available + reserved.
CREATE TABLE stocks
(
    variant_id uuid        NOT NULL,
    available  int         NOT NULL,
    reserved   int         NOT NULL DEFAULT 0,
    updated_at timestamptz NOT NULL,
    CONSTRAINT pk_stocks PRIMARY KEY (variant_id),
    CONSTRAINT ck_stocks_available CHECK (available >= 0),
    CONSTRAINT ck_stocks_reserved CHECK (reserved >= 0)
);
