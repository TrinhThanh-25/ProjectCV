-- Vouchers at checkout (vouchers spec, Schema). An Order keeps its two discounts and the shop voucher's code, a
-- Checkout the Platform voucher's code and the whole Platform discount, so the amounts stay explained after the
-- voucher changes. Shipping is never discounted. The Orders of a Checkout take the Platform discount as shares.
ALTER TABLE checkouts
    ADD COLUMN platform_voucher_code   varchar(20),
    ADD COLUMN platform_discount_total numeric(19, 2) NOT NULL DEFAULT 0,
    ADD CONSTRAINT ck_checkouts_platform_discount_total CHECK (platform_discount_total >= 0);

ALTER TABLE orders
    ADD COLUMN shop_discount      numeric(19, 2) NOT NULL DEFAULT 0,
    ADD COLUMN platform_discount  numeric(19, 2) NOT NULL DEFAULT 0,
    ADD COLUMN shop_voucher_code  varchar(20),
    DROP CONSTRAINT ck_orders_payable_total,
    ADD CONSTRAINT ck_orders_discounts CHECK (shop_discount >= 0 AND platform_discount >= 0
        AND shop_discount + platform_discount <= merchandise_total),
    ADD CONSTRAINT ck_orders_payable_total CHECK (payable_total >= 0
        AND payable_total = merchandise_total - shop_discount - platform_discount + shipping_fee);
