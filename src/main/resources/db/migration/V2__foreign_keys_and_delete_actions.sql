-- Foreign key và hành vi xóa; chạy sau V1.
-- RESTRICT giữ lịch sử giao dịch; CASCADE chỉ xóa dữ liệu phụ thuộc.

ALTER TABLE addresses
    ADD CONSTRAINT fk_addresses_user_id
    FOREIGN KEY (user_id) REFERENCES users(id) ON DELETE CASCADE;

ALTER TABLE cart_items
    ADD CONSTRAINT fk_cart_items_cart_id
    FOREIGN KEY (cart_id) REFERENCES carts(id) ON DELETE CASCADE;

ALTER TABLE cart_items
    ADD CONSTRAINT fk_cart_items_product_variant_id
    FOREIGN KEY (product_variant_id) REFERENCES product_variants(id) ON DELETE CASCADE;

ALTER TABLE cart_shop_vouchers
    ADD CONSTRAINT fk_cart_shop_vouchers_cart_id
    FOREIGN KEY (cart_id) REFERENCES carts(id) ON DELETE CASCADE;

ALTER TABLE cart_shop_vouchers
    ADD CONSTRAINT fk_cart_shop_vouchers_shop_voucher_id
    FOREIGN KEY (shop_voucher_id) REFERENCES shop_vouchers(id) ON DELETE CASCADE;

ALTER TABLE carts
    ADD CONSTRAINT fk_carts_platform_voucher_id
    FOREIGN KEY (platform_voucher_id) REFERENCES platform_vouchers(id) ON DELETE SET NULL;

ALTER TABLE carts
    ADD CONSTRAINT fk_carts_user_id
    FOREIGN KEY (user_id) REFERENCES users(id) ON DELETE CASCADE;

ALTER TABLE categories
    ADD CONSTRAINT fk_categories_parent_id
    FOREIGN KEY (parent_id) REFERENCES categories(id) ON DELETE SET NULL;

ALTER TABLE checkouts
    ADD CONSTRAINT fk_checkouts_user_id
    FOREIGN KEY (user_id) REFERENCES users(id) ON DELETE RESTRICT;

ALTER TABLE inventories
    ADD CONSTRAINT fk_inventories_product_variant_id
    FOREIGN KEY (product_variant_id) REFERENCES product_variants(id) ON DELETE CASCADE;

ALTER TABLE order_items
    ADD CONSTRAINT fk_order_items_order_id
    FOREIGN KEY (order_id) REFERENCES orders(id) ON DELETE RESTRICT;

ALTER TABLE order_items
    ADD CONSTRAINT fk_order_items_product_variant_id
    FOREIGN KEY (product_variant_id) REFERENCES product_variants(id) ON DELETE RESTRICT;

ALTER TABLE orders
    ADD CONSTRAINT fk_orders_checkout_id
    FOREIGN KEY (checkout_id) REFERENCES checkouts(id) ON DELETE RESTRICT;

ALTER TABLE orders
    ADD CONSTRAINT fk_orders_shop_id
    FOREIGN KEY (shop_id) REFERENCES shops(id) ON DELETE RESTRICT;

ALTER TABLE payments
    ADD CONSTRAINT fk_payments_order_id
    FOREIGN KEY (order_id) REFERENCES orders(id) ON DELETE RESTRICT;

ALTER TABLE product_images
    ADD CONSTRAINT fk_product_images_product_id
    FOREIGN KEY (product_id) REFERENCES products(id) ON DELETE RESTRICT;

ALTER TABLE product_variants
    ADD CONSTRAINT fk_product_variants_product_id
    FOREIGN KEY (product_id) REFERENCES products(id) ON DELETE RESTRICT;

ALTER TABLE products
    ADD CONSTRAINT fk_products_category_id
    FOREIGN KEY (category_id) REFERENCES categories(id) ON DELETE RESTRICT;

ALTER TABLE products
    ADD CONSTRAINT fk_products_shop_id
    FOREIGN KEY (shop_id) REFERENCES shops(id) ON DELETE RESTRICT;

ALTER TABLE review_images
    ADD CONSTRAINT fk_review_images_review_id
    FOREIGN KEY (review_id) REFERENCES reviews(id) ON DELETE RESTRICT;

ALTER TABLE reviews
    ADD CONSTRAINT fk_reviews_order_item_id
    FOREIGN KEY (order_item_id) REFERENCES order_items(id) ON DELETE RESTRICT;

ALTER TABLE reviews
    ADD CONSTRAINT fk_reviews_user_id
    FOREIGN KEY (user_id) REFERENCES users(id) ON DELETE RESTRICT;

ALTER TABLE role_permissions
    ADD CONSTRAINT fk_role_permissions_permission_id
    FOREIGN KEY (permission_id) REFERENCES permissions(id) ON DELETE CASCADE;

ALTER TABLE role_permissions
    ADD CONSTRAINT fk_role_permissions_role_id
    FOREIGN KEY (role_id) REFERENCES roles(id) ON DELETE CASCADE;

ALTER TABLE shops
    ADD CONSTRAINT fk_shops_owner_id
    FOREIGN KEY (owner_id) REFERENCES users(id) ON DELETE RESTRICT;

ALTER TABLE social_accounts
    ADD CONSTRAINT fk_social_accounts_user_id
    FOREIGN KEY (user_id) REFERENCES users(id) ON DELETE CASCADE;

ALTER TABLE user_roles
    ADD CONSTRAINT fk_user_roles_role_id
    FOREIGN KEY (role_id) REFERENCES roles(id) ON DELETE CASCADE;

ALTER TABLE user_roles
    ADD CONSTRAINT fk_user_roles_user_id
    FOREIGN KEY (user_id) REFERENCES users(id) ON DELETE CASCADE;

ALTER TABLE user_shop_follows
    ADD CONSTRAINT fk_user_shop_follows_shop_id
    FOREIGN KEY (shop_id) REFERENCES shops(id) ON DELETE CASCADE;

ALTER TABLE user_shop_follows
    ADD CONSTRAINT fk_user_shop_follows_user_id
    FOREIGN KEY (user_id) REFERENCES users(id) ON DELETE CASCADE;

ALTER TABLE wishlist
    ADD CONSTRAINT fk_wishlist_product_id
    FOREIGN KEY (product_id) REFERENCES products(id) ON DELETE CASCADE;

ALTER TABLE wishlist
    ADD CONSTRAINT fk_wishlist_user_id
    FOREIGN KEY (user_id) REFERENCES users(id) ON DELETE CASCADE;

ALTER TABLE media_assets
    ADD CONSTRAINT fk_media_assets_user_id
    FOREIGN KEY (user_id) REFERENCES users(id) ON DELETE RESTRICT;

ALTER TABLE platform_voucher_redemptions
    ADD CONSTRAINT fk_platform_voucher_redemptions_checkout_id
    FOREIGN KEY (checkout_id) REFERENCES checkouts(id) ON DELETE RESTRICT;

ALTER TABLE platform_voucher_redemptions
    ADD CONSTRAINT fk_platform_voucher_redemptions_platform_voucher_id
    FOREIGN KEY (platform_voucher_id) REFERENCES platform_vouchers(id) ON DELETE RESTRICT;

ALTER TABLE shipment_items
    ADD CONSTRAINT fk_shipment_items_order_item_id
    FOREIGN KEY (order_item_id) REFERENCES order_items(id) ON DELETE RESTRICT;

ALTER TABLE shipment_items
    ADD CONSTRAINT fk_shipment_items_shipment_id
    FOREIGN KEY (shipment_id) REFERENCES shipments(id) ON DELETE RESTRICT;

ALTER TABLE shipment_tracking_events
    ADD CONSTRAINT fk_shipment_tracking_events_shipment_id
    FOREIGN KEY (shipment_id) REFERENCES shipments(id) ON DELETE RESTRICT;

ALTER TABLE shipments
    ADD CONSTRAINT fk_shipments_carrier_id
    FOREIGN KEY (carrier_id) REFERENCES carriers(id) ON DELETE RESTRICT;

ALTER TABLE shipments
    ADD CONSTRAINT fk_shipments_order_id
    FOREIGN KEY (order_id) REFERENCES orders(id) ON DELETE RESTRICT;

ALTER TABLE shop_voucher_redemptions
    ADD CONSTRAINT fk_shop_voucher_redemptions_order_id
    FOREIGN KEY (order_id) REFERENCES orders(id) ON DELETE RESTRICT;

ALTER TABLE shop_voucher_redemptions
    ADD CONSTRAINT fk_shop_voucher_redemptions_shop_voucher_id
    FOREIGN KEY (shop_voucher_id) REFERENCES shop_vouchers(id) ON DELETE RESTRICT;

ALTER TABLE shop_vouchers
    ADD CONSTRAINT fk_shop_vouchers_shop_id
    FOREIGN KEY (shop_id) REFERENCES shops(id) ON DELETE RESTRICT;

ALTER TABLE user_platform_vouchers
    ADD CONSTRAINT fk_user_platform_vouchers_platform_voucher_id
    FOREIGN KEY (platform_voucher_id) REFERENCES platform_vouchers(id) ON DELETE CASCADE;

ALTER TABLE user_platform_vouchers
    ADD CONSTRAINT fk_user_platform_vouchers_user_id
    FOREIGN KEY (user_id) REFERENCES users(id) ON DELETE CASCADE;
