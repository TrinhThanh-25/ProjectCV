DO $$
BEGIN
    IF EXISTS (SELECT 1 FROM orders WHERE order_status = 'CANCELLED') THEN
        RAISE EXCEPTION 'Cannot remove CANCELLED order status while cancelled orders still exist';
    END IF;
    IF EXISTS (SELECT 1 FROM checkouts WHERE checkout_status = 'CANCELLED') THEN
        RAISE EXCEPTION 'Cannot remove CANCELLED checkout status while cancelled checkouts still exist';
    END IF;
    IF EXISTS (SELECT 1 FROM payments WHERE payment_status IN ('CANCELLED', 'REFUNDED')) THEN
        RAISE EXCEPTION 'Cannot remove legacy payment statuses while matching payments still exist';
    END IF;
    IF EXISTS (SELECT 1 FROM shipments WHERE shipment_status = 'RETURNED') THEN
        RAISE EXCEPTION 'Cannot remove RETURNED shipment status while returned shipments still exist';
    END IF;
    IF EXISTS (SELECT 1 FROM shipment_tracking_events WHERE status = 'RETURNED') THEN
        RAISE EXCEPTION 'Cannot remove RETURNED tracking status while matching events still exist';
    END IF;
END $$;

DELETE FROM role_permissions
WHERE permission_id IN (
    SELECT id FROM permissions WHERE permission_name = 'RETURN_REQUEST_MANAGE'
);
DELETE FROM permissions WHERE permission_name = 'RETURN_REQUEST_MANAGE';

DROP TABLE IF EXISTS return_items;
DROP TABLE IF EXISTS refunds;
DROP TABLE IF EXISTS return_requests;

ALTER TABLE orders DROP CONSTRAINT IF EXISTS orders_order_status_check;
ALTER TABLE orders ADD CONSTRAINT orders_order_status_check
    CHECK (order_status IN ('PENDING', 'CONFIRMED', 'PROCESSING', 'SHIPPED', 'DELIVERED', 'COMPLETED'));

ALTER TABLE checkouts DROP CONSTRAINT IF EXISTS checkouts_checkout_status_check;
ALTER TABLE checkouts ADD CONSTRAINT checkouts_checkout_status_check
    CHECK (checkout_status IN ('PENDING', 'COMPLETED', 'EXPIRED'));

ALTER TABLE payments DROP CONSTRAINT IF EXISTS payments_payment_status_check;
ALTER TABLE payments ADD CONSTRAINT payments_payment_status_check
    CHECK (payment_status IN ('PENDING', 'SUCCESS', 'FAILED'));

ALTER TABLE shipments DROP CONSTRAINT IF EXISTS shipments_shipment_status_check;
ALTER TABLE shipments ADD CONSTRAINT shipments_shipment_status_check
    CHECK (shipment_status IN ('PENDING', 'READY_TO_SHIP', 'SHIPPED', 'IN_TRANSIT', 'DELIVERED', 'FAILED'));

ALTER TABLE shipment_tracking_events
    DROP CONSTRAINT IF EXISTS shipment_tracking_events_status_check;
ALTER TABLE shipment_tracking_events
    ADD CONSTRAINT shipment_tracking_events_status_check
    CHECK (status IN ('PENDING', 'READY_TO_SHIP', 'SHIPPED', 'IN_TRANSIT', 'DELIVERED', 'FAILED'));

ALTER TABLE permissions DROP CONSTRAINT IF EXISTS permissions_permission_name_check;
ALTER TABLE permissions ADD CONSTRAINT permissions_permission_name_check
    CHECK (permission_name IN (
        'PROFILE_MANAGE',
        'ADDRESS_MANAGE',
        'CART_MANAGE',
        'WISHLIST_MANAGE',
        'SHOP_FOLLOW_MANAGE',
        'ORDER_MANAGE',
        'PAYMENT_MANAGE',
        'REVIEW_MANAGE',
        'SHIPMENT_READ',
        'PLATFORM_VOUCHER_READ',
        'MEDIA_MANAGE',
        'USER_MANAGE',
        'PLATFORM_VOUCHER_MANAGE'
    ));
