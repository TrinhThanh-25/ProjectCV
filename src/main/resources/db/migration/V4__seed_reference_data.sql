-- Statuses, payment methods and other enums are constrained by V1, not lookup tables.
-- Seed only application authorities; do not create accounts or transactional data.

INSERT INTO roles (role_name)
VALUES ('USER'), ('ADMIN')
ON CONFLICT (role_name) DO NOTHING;

INSERT INTO permissions (permission_name)
VALUES
    ('PROFILE_MANAGE'),
    ('ADDRESS_MANAGE'),
    ('CART_MANAGE'),
    ('WISHLIST_MANAGE'),
    ('SHOP_FOLLOW_MANAGE'),
    ('ORDER_MANAGE'),
    ('PAYMENT_MANAGE'),
    ('REVIEW_MANAGE'),
    ('SHIPMENT_READ'),
    ('PLATFORM_VOUCHER_READ'),
    ('MEDIA_MANAGE'),
    ('USER_MANAGE'),
    ('PLATFORM_VOUCHER_MANAGE')
ON CONFLICT (permission_name) DO NOTHING;

-- Default customers can manage their own resources and upload avatar/review images.
INSERT INTO role_permissions (role_id, permission_id)
SELECT role.id, permission.id
FROM roles AS role
CROSS JOIN permissions AS permission
WHERE role.role_name = 'USER'
    AND permission.permission_name IN (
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
        'MEDIA_MANAGE'
    )
ON CONFLICT (role_id, permission_id) DO NOTHING;

-- ADMIN has normal application permissions as well as administrative permissions.
INSERT INTO role_permissions (role_id, permission_id)
SELECT role.id, permission.id
FROM roles AS role
CROSS JOIN permissions AS permission
WHERE role.role_name = 'ADMIN'
ON CONFLICT (role_id, permission_id) DO NOTHING;
