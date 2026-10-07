ALTER TABLE carts ADD COLUMN platform_voucher_id bigint;

UPDATE carts c
SET platform_voucher_id = upv.platform_voucher_id
FROM user_platform_vouchers upv
WHERE c.user_platform_voucher_id = upv.id;

ALTER TABLE carts
    ADD CONSTRAINT fk_carts_platform_voucher_id
    FOREIGN KEY (platform_voucher_id) REFERENCES platform_vouchers(id);

ALTER TABLE carts DROP CONSTRAINT fk_carts_user_platform_voucher_id;
ALTER TABLE carts DROP COLUMN user_platform_voucher_id;
ALTER TABLE carts ALTER COLUMN user_id SET NOT NULL;
