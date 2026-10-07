# BCNF audit

Phạm vi kiểm tra là schema hiện tại sau migration `V5__remove_order_cancellation_returns_and_refunds.sql`.
Các miền return request và refund đã bị loại khỏi mô hình.

## Kết quả

Mọi quan hệ hiện tại đạt BCNF theo các functional dependency được thể hiện bằng primary key,
unique key và foreign key trong schema. Với mỗi dependency không tầm thường `X -> Y`, `X` là
superkey của chính relation chứa dependency đó.

| Nhóm relation | Candidate key ngoài primary key | Kết quả |
| --- | --- | --- |
| `users`, `roles`, `permissions`, `carriers` | Các cột định danh nghiệp vụ có `UNIQUE` | BCNF |
| `social_accounts` | `(provider, provider_user_id)` | BCNF |
| `shops`, `carts` | `owner_id`, `user_id` | BCNF |
| `product_variants` | `sku`, `(product_id, option_combination)` | BCNF |
| `inventories` | `product_variant_id` | BCNF |
| `orders` | `order_number`, `(checkout_id, shop_id)` | BCNF |
| `order_items` | `(order_id, product_variant_id)` | BCNF |
| `payments` | `provider_reference` khi có giá trị | BCNF |
| `shipments` | `tracking_number` | BCNF |
| `shipment_items` | `(shipment_id, order_item_id)` | BCNF |
| `reviews` | `order_item_id` | BCNF |
| `platform_voucher_redemptions` | `checkout_id` khi có giá trị | BCNF |
| `shop_voucher_redemptions` | `order_id` khi có giá trị | BCNF |
| `user_platform_vouchers` | `(user_id, platform_voucher_id)` | BCNF |
| `user_shop_follows` | `(user_id, shop_id)` | BCNF |
| `wishlist` | `(user_id, product_id)` | BCNF |
| `cart_items` | `(cart_id, product_variant_id)` | BCNF |
| `cart_shop_vouchers` | `(cart_id, shop_voucher_id)` | BCNF |
| `user_roles`, `role_permissions` | Toàn bộ composite primary key | BCNF |
| Các relation còn lại | Chỉ có primary key làm determinant nội bộ | BCNF |

## Lưu ý về dependency liên bảng

Các quy tắc như product variant thuộc một shop thông qua product, payment thuộc order, shipment
item phải cùng order với shipment, hoặc review phải thuộc người mua là invariant liên bảng. Chúng
không tạo functional dependency dư thừa trong một relation vì schema không lưu lặp lại các khóa
suy diễn đó. Các invariant này cần được bảo vệ ở service hoặc bằng constraint/trigger riêng khi
phạm vi dự án yêu cầu.

## Lifecycle được giữ lại

- Order: `PENDING -> CONFIRMED -> PROCESSING -> SHIPPED -> DELIVERED -> COMPLETED`.
- Checkout: `PENDING -> COMPLETED`; `EXPIRED` dành cho checkout không hoàn tất.
- Payment: `PENDING -> SUCCESS` hoặc `PENDING -> FAILED`.
- Shipment: `PENDING -> READY_TO_SHIP -> SHIPPED -> IN_TRANSIT -> DELIVERED`; `FAILED` là lỗi giao vận.

Không còn relation, endpoint, permission hoặc trạng thái dành riêng cho cancel order, return request
hay refund trong phiên bản này.
