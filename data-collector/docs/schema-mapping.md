# Backend → Dataset mapping

Read-only inspection of current Java entities and ERD. Exact fields/enums and source
hashes are recorded in `backend-schema.json`. This is a collector schema, not a SQL
import schema; ETL remains a separate future task.

| Backend entity | Dataset / origin | Notes |
|---|---|---|
| User | synthetic/users | Private identity synthetic; no real account database harvesting |
| Role | synthetic/roles | Current enum USER/ADMIN; derive explicitly at generation time |
| Permission | synthetic/permissions | Use backend PermissionName enum; not marketplace data |
| Address | synthetic/addresses | Synthetic recipient/address only |
| SocialAccount | synthetic/social_accounts | Optional demo relation; never real provider credentials |
| Shop | real/<source>/normalized/shops | source shop ID, name, public stats, avatar/banner; owner FK later ETL |
| Category | real/<source>/normalized/categories | Phase 2; product category name may already be observed |
| Product | real/<source>/normalized/products | source ID/name/description/category/brand/images/public price/stats |
| ProductVariant | real/<source>/normalized/variants | Phase 2; no invented options/stock on REAL records |
| Inventory | synthetic/inventories | Public stock if observed remains raw observation; normalized import separate |
| Cart | synthetic/carts | One cart per synthetic user |
| CartItem | synthetic/cart_items | Unique cart/variant; quantity, selected, addedAt |
| CartShopVoucher | synthetic/cart_shop_vouchers | Voucher selection of each shop group |
| Checkout | synthetic/checkouts | Belongs to user; orders grouped by shop |
| Order | synthetic/orders | Exactly one shop per order; shares checkout; use current OrderStatus enum |
| OrderItem | synthetic/order_items | Variant belongs to order shop; price/name/options/image snapshots |
| Payment | synthetic/payments | Multiple attempts per order; PENDING/SUCCESS/FAILED |
| Review | real/<source>/normalized/reviews | Phase 2; public text/rating/image; private orderItem FK cannot be crawled |
| Wishlist | synthetic/wishlists | User/product unique pair with addedAt |
| UserShopFollow | synthetic/follows | User/shop unique pair with followedAt |
| PlatformVoucher | real/.../normalized/platform_vouchers or synthetic/platform_vouchers | Phase 2/6; only explicit public voucher terms are REAL |
| UserPlatformVoucher | synthetic/user_platform_vouchers | Private allocation/remaining uses |
| PlatformVoucherRedemption | synthetic/platform_voucher_redemptions | Checkout-level discount history |
| ShopVoucher | real/.../normalized/shop_vouchers or synthetic/shop_vouchers | Public shop voucher preferred |
| ShopVoucherRedemption | synthetic/shop_voucher_redemptions | Order-level discount history |
| Carrier | synthetic/carriers or public carrier metadata | Must preserve origin explicitly |
| Shipment | synthetic/shipments | References order, carrier; timestamps follow lifecycle |
| ShipmentItem | synthetic/shipment_items | References orderItem from SAME order |
| ShipmentTrackingEvent | synthetic/shipment_tracking_events | Chronological tracking events |
| MediaAsset | future ETL suggestion | Entity currently has only id/user; collector image index stores full media metadata separately |

Images are collections/scalars in current backend: User/Shop profile, Category icon,
Product list, ProductVariant single image, Review list, OrderItem imageUrlSnapshot.
No separate ProductImage/ReviewImage Java entity exists. Collector stores binary image
pool and rich provenance independently; public shop banners remain metadata even if
the current Shop entity has no banner field.

Missing REAL fields remain null. Do not fabricate ACTIVE status, stock, owner, joined
date from a relative string, or a private review/orderItem relation. Relative join info
is preserved as text; any normalized import suggestion must be separate from observed
source data. Public rating/sold count are external observations, not fabricated app
orders/reviews. Source IDs are namespaced by platform; cross-platform records stay separate.

Dataset validation of synthetic FK/unique cardinalities will be added with Phase 7.
Current Phase 1 only collects public products/shops, their images, and provenance.
