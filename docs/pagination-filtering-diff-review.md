# Báo cáo diff Pagination, Sorting & Filtering

71 file đối chiếu · 28 mới · 43 sửa · +2896/−100 dòng.

> Không có snapshot ngay trước pagination/filtering. Baseline được dựng lại từ snapshot + patch idempotency đã công bố và kiểm chứng. Diff này giới hạn ở các file liên quan, nhưng có thể gồm thay đổi xen giữa hai mốc; không phải audit chính xác chỉ riêng đợt pagination/filtering.

[HTML](pagination-filtering-diff/review.html) · [Patch](pagination-filtering-diff/implementation.patch) · [Manifest](pagination-filtering-diff/manifest.json)

## Mục lục

- [src/main/java/com/example/demo/common/exception/FilterValidationException.java](#file-015) — Lỗi filter có tên trường để trả ApiError.fieldErrors, bao gồm variantId không thuộc product.

<a id="file-015"></a>
## src/main/java/com/example/demo/common/exception/FilterValidationException.java

**1. Hạ tầng dùng chung · new · +14/−0**

Lỗi filter có tên trường để trả ApiError.fieldErrors, bao gồm variantId không thuộc product.

```diff
diff --git a/src/main/java/com/example/demo/common/exception/FilterValidationException.java b/src/main/java/com/example/demo/common/exception/FilterValidationException.java
new file mode 100644
--- /dev/null
+++ b/src/main/java/com/example/demo/common/exception/FilterValidationException.java
@@ -0,0 +1,14 @@
+package com.example.demo.common.exception;
+
+public class FilterValidationException extends BusinessValidationException {
+    private final String field;
+
+    public FilterValidationException(String field, String message) {
+        super(message);
+        this.field = field;
+    }
+
+    public String getField() {
+        return field;
+    }
+}
```
- [src/main/java/com/example/demo/common/exception/GlobalExceptionHandler.java](#file-016) — Bổ sung ánh xạ lỗi filter sang HTTP 400 và fieldErrors; giữ hợp đồng ApiError.

<a id="file-016"></a>
## src/main/java/com/example/demo/common/exception/GlobalExceptionHandler.java

**1. Hạ tầng dùng chung · modified · +5/−0**

Bổ sung ánh xạ lỗi filter sang HTTP 400 và fieldErrors; giữ hợp đồng ApiError.

```diff
diff --git a/src/main/java/com/example/demo/common/exception/GlobalExceptionHandler.java b/src/main/java/com/example/demo/common/exception/GlobalExceptionHandler.java
--- a/src/main/java/com/example/demo/common/exception/GlobalExceptionHandler.java
+++ b/src/main/java/com/example/demo/common/exception/GlobalExceptionHandler.java
@@ -41,8 +41,13 @@
     public ResponseEntity<ApiError> invalidRefreshToken(
         InvalidRefreshTokenException exception, HttpServletRequest request
     ) {
         return response(HttpStatus.UNAUTHORIZED, exception.getMessage(), request, Map.of());
+    }
+
+    @ExceptionHandler(FilterValidationException.class)
+    public ResponseEntity<ApiError> filterValidation(FilterValidationException exception, HttpServletRequest request) {
+        return ResponseEntity.badRequest().body(ApiError.builder().timestamp(Instant.now()).status(400).error("Bad Request").message(exception.getMessage()).path(request.getRequestURI()).fieldErrors(Map.of(exception.getField(),exception.getMessage())).build());
     }
 
     @ExceptionHandler(BusinessValidationException.class)
     public ResponseEntity<ApiError> businessValidation(
```
- [src/main/java/com/example/demo/common/pagination/PaginationSupport.java](#file-017) — Giữ kiểm tra page/size/sort và ánh xạ public aliases; bổ sung tie-breaker cho newest.

<a id="file-017"></a>
## src/main/java/com/example/demo/common/pagination/PaginationSupport.java

**1. Hạ tầng dùng chung · modified · +1/−1**

Giữ kiểm tra page/size/sort và ánh xạ public aliases; bổ sung tie-breaker cho newest.

```diff
diff --git a/src/main/java/com/example/demo/common/pagination/PaginationSupport.java b/src/main/java/com/example/demo/common/pagination/PaginationSupport.java
--- a/src/main/java/com/example/demo/common/pagination/PaginationSupport.java
+++ b/src/main/java/com/example/demo/common/pagination/PaginationSupport.java
@@ -48,9 +48,9 @@
                 orders.add(new Sort.Order(order.getDirection(), path));
             }
         }
         if (!properties.contains("id")) {
-            orders.add(Sort.Order.asc("id"));
+            orders.add(properties.contains("firstPublishedAt") ? Sort.Order.desc("id") : Sort.Order.asc("id"));
         }
         return PageRequest.of(pageable.getPageNumber(), pageable.getPageSize(), Sort.by(orders));
     }
```
- [src/main/java/com/example/demo/common/pagination/SortPolicy.java](#file-018) — Bắt buộc createdAt DESC sau rating của review và từ chối chiều secondary sort xung đột.

<a id="file-018"></a>
## src/main/java/com/example/demo/common/pagination/SortPolicy.java

**1. Hạ tầng dùng chung · new · +27/−0**

Bắt buộc createdAt DESC sau rating của review và từ chối chiều secondary sort xung đột.

```diff
diff --git a/src/main/java/com/example/demo/common/pagination/SortPolicy.java b/src/main/java/com/example/demo/common/pagination/SortPolicy.java
new file mode 100644
--- /dev/null
+++ b/src/main/java/com/example/demo/common/pagination/SortPolicy.java
@@ -0,0 +1,27 @@
+package com.example.demo.common.pagination;
+
+import com.example.demo.common.validation.FilterParameters;
+
+import org.springframework.data.domain.*;
+import org.springframework.util.MultiValueMap;
+
+import java.util.*;
+
+public final class SortPolicy {
+    private SortPolicy() {}
+
+    public static Pageable review(Pageable p, MultiValueMap<String, String> raw) {
+        if (p.getSort().getOrderFor("rating") == null) return p;
+        for (String expression : raw.getOrDefault("sort", List.of()))
+            if (expression.equalsIgnoreCase("createdAt,asc") || expression.equals("createdAt"))
+                FilterParameters.fail("Rating requires createdAt DESC");
+        var result = new ArrayList<Sort.Order>();
+        for (var o : p.getSort()) {
+            if (!o.getProperty().equals("createdAt")) {
+                result.add(o);
+                if (o.getProperty().equals("rating")) result.add(Sort.Order.desc("createdAt"));
+            }
+        }
+        return PageRequest.of(p.getPageNumber(), p.getPageSize(), Sort.by(result));
+    }
+}
```
- [src/main/java/com/example/demo/common/validation/FilterParameters.java](#file-019) — Kiểm tra allowlist query parameters, scalar lặp, boolean, khoảng ngày; chuyển ngày Việt Nam thành Instant.

<a id="file-019"></a>
## src/main/java/com/example/demo/common/validation/FilterParameters.java

**1. Hạ tầng dùng chung · new · +53/−0**

Kiểm tra allowlist query parameters, scalar lặp, boolean, khoảng ngày; chuyển ngày Việt Nam thành Instant.

```diff
diff --git a/src/main/java/com/example/demo/common/validation/FilterParameters.java b/src/main/java/com/example/demo/common/validation/FilterParameters.java
new file mode 100644
--- /dev/null
+++ b/src/main/java/com/example/demo/common/validation/FilterParameters.java
@@ -0,0 +1,53 @@
+package com.example.demo.common.validation;
+
+import com.example.demo.common.exception.BusinessValidationException;
+
+import org.springframework.util.MultiValueMap;
+
+import java.time.*;
+import java.util.*;
+
+public final class FilterParameters {
+    private FilterParameters() {}
+
+    public static void validate(
+            MultiValueMap<String, String> p, Set<String> allowed, Set<String> multiple) {
+        p.forEach(
+                (k, v) -> {
+                    if (!allowed.contains(k)) fail("Unknown parameter: " + k);
+                    if (!multiple.contains(k) && v.size() != 1) fail("Repeated parameter: " + k);
+                    if (Set.of("inStock", "hasImages", "hasComment", "applicableToCart").contains(k)
+                            && v.stream().anyMatch(x -> !"true".equals(x) && !"false".equals(x)))
+                        fail("Invalid boolean: " + k);
+                    if (v.stream().anyMatch(x -> x == null || x.isBlank()))
+                        fail("Empty parameter: " + k);
+                });
+    }
+
+    public static Set<String> allowed(String... filters) {
+        var s = new HashSet<>(List.of("page", "size", "sort"));
+        s.addAll(List.of(filters));
+        return s;
+    }
+
+    public static void fail(String message) {
+        throw new BusinessValidationException(message);
+    }
+
+    public static Instant start(LocalDate date) {
+        return date == null ? null : date.atStartOfDay(ZoneId.of("Asia/Ho_Chi_Minh")).toInstant();
+    }
+
+    public static Instant end(LocalDate date) {
+        try {
+            return date == null ? null : start(date.plusDays(1));
+        } catch (DateTimeException ex) {
+            throw new BusinessValidationException("Date boundary is out of range");
+        }
+    }
+
+    public static void dates(LocalDate from, LocalDate to) {
+        if (from != null && to != null && from.isAfter(to)) fail("Date range is reversed");
+        if (to != null) end(to);
+    }
+}
```
- [src/main/java/com/example/demo/catalog/controller/ProductController.java](#file-007) — Bind DTO filter, validate raw parameters, chuẩn hóa sort và gọi service. Giữ authorization/ownership hiện có; search/category không nằm trong scope.

<a id="file-007"></a>
## src/main/java/com/example/demo/catalog/controller/ProductController.java

**2. Catalog, reviews & wishlist · modified · +30/−7**

Bind DTO filter, validate raw parameters, chuẩn hóa sort và gọi service. Giữ authorization/ownership hiện có; search/category không nằm trong scope.

```diff
diff --git a/src/main/java/com/example/demo/catalog/controller/ProductController.java b/src/main/java/com/example/demo/catalog/controller/ProductController.java
--- a/src/main/java/com/example/demo/catalog/controller/ProductController.java
+++ b/src/main/java/com/example/demo/catalog/controller/ProductController.java
@@ -1,13 +1,11 @@
 package com.example.demo.catalog.controller;
 
 import com.example.demo.catalog.dto.response.ProductCardResponse;
 import com.example.demo.catalog.dto.response.ProductDetailResponse;
-import com.example.demo.catalog.dto.response.ProductVariantResponse;
 import com.example.demo.catalog.service.ProductService;
 import com.example.demo.common.pagination.PaginationSupport;
 import com.example.demo.common.response.PageResponse;
-import java.util.List;
 import java.util.Map;
 import org.springframework.data.domain.Pageable;
 import org.springframework.data.domain.Sort;
 import org.springframework.data.web.PageableDefault;
@@ -22,9 +20,24 @@
 @RestController
 @RequestMapping("/api/products")
 public class ProductController {
 
-    private static final Map<String, String> SORT_FIELDS = Map.of("id", "id", "productName", "productName");
+    private static final Map<String, String> SORT_FIELDS =
+            Map.of(
+                    "id",
+                    "id",
+                    "productName",
+                    "productName",
+                    "price",
+                    "price",
+                    "rating",
+                    "rating",
+                    "soldCount",
+                    "soldCount",
+                    "reviewCount",
+                    "reviewCount",
+                    "firstPublishedAt",
+                    "firstPublishedAt");
 
     private final ProductService productService;
 
     public ProductController(ProductService productService) {
@@ -32,12 +45,22 @@
     }
 
     @GetMapping
     public ResponseEntity<PageResponse<ProductCardResponse>> getProducts(
-        @PageableDefault(size = 20, sort = "id", direction = Sort.Direction.DESC) Pageable pageable,
-        @RequestParam MultiValueMap<String, String> parameters
-    ) {
-        PageResponse<ProductCardResponse> products = productService.getProducts(PaginationSupport.prepare(pageable, SORT_FIELDS, parameters));
+            @jakarta.validation.Valid @org.springframework.web.bind.annotation.ModelAttribute
+                    com.example.demo.catalog.dto.request.ProductFilter filter,
+            @PageableDefault(size = 20, sort = "id", direction = Sort.Direction.DESC)
+                    Pageable pageable,
+            @RequestParam MultiValueMap<String, String> parameters) {
+        com.example.demo.common.validation.FilterParameters.validate(
+                parameters,
+                com.example.demo.common.validation.FilterParameters.allowed(
+                        "minPrice", "maxPrice", "minRating", "inStock"),
+                java.util.Set.of("sort"));
+        filter.validate();
+        PageResponse<ProductCardResponse> products =
+                productService.getProducts(
+                        PaginationSupport.prepare(pageable, SORT_FIELDS, parameters), filter);
         return ResponseEntity.ok(products);
     }
 
     @GetMapping("/{productId}")
```
- [src/main/java/com/example/demo/catalog/dto/request/ProductFilter.java](#file-008) — DTO minPrice/maxPrice/minRating/inStock; validation giá không âm, rating nguyên 1–5 và range.

<a id="file-008"></a>
## src/main/java/com/example/demo/catalog/dto/request/ProductFilter.java

**2. Catalog, reviews & wishlist · new · +29/−0**

DTO minPrice/maxPrice/minRating/inStock; validation giá không âm, rating nguyên 1–5 và range.

```diff
diff --git a/src/main/java/com/example/demo/catalog/dto/request/ProductFilter.java b/src/main/java/com/example/demo/catalog/dto/request/ProductFilter.java
new file mode 100644
--- /dev/null
+++ b/src/main/java/com/example/demo/catalog/dto/request/ProductFilter.java
@@ -0,0 +1,29 @@
+package com.example.demo.catalog.dto.request;
+
+import com.example.demo.common.validation.FilterParameters;
+
+import jakarta.validation.constraints.*;
+
+import lombok.Data;
+
+import java.math.BigDecimal;
+
+@Data
+public class ProductFilter {
+    @DecimalMin("0")
+    private BigDecimal minPrice;
+
+    @DecimalMin("0")
+    private BigDecimal maxPrice;
+
+    @Min(1)
+    @Max(5)
+    private Integer minRating;
+
+    private Boolean inStock;
+
+    public void validate() {
+        if (minPrice != null && maxPrice != null && minPrice.compareTo(maxPrice) > 0)
+            FilterParameters.fail("Price range is reversed");
+    }
+}
```
- [src/main/java/com/example/demo/catalog/entity/Product.java](#file-009) — Theo dõi firstPublishedAt và publicationHistoryUnknown; callback bảo toàn lịch sử publication.

<a id="file-009"></a>
## src/main/java/com/example/demo/catalog/entity/Product.java

**2. Catalog, reviews & wishlist · modified · +14/−0**

Theo dõi firstPublishedAt và publicationHistoryUnknown; callback bảo toàn lịch sử publication.

```diff
diff --git a/src/main/java/com/example/demo/catalog/entity/Product.java b/src/main/java/com/example/demo/catalog/entity/Product.java
--- a/src/main/java/com/example/demo/catalog/entity/Product.java
+++ b/src/main/java/com/example/demo/catalog/entity/Product.java
@@ -32,8 +32,22 @@
 @Table(name = "products")
 @Getter
 @Setter
 public class Product {
+
+    @Column(name = "first_published_at")
+    private java.time.Instant firstPublishedAt;
+
+    @Column(name = "publication_history_unknown", nullable = false)
+    private boolean publicationHistoryUnknown;
+
+    @jakarta.persistence.PrePersist
+    @jakarta.persistence.PreUpdate
+    private void recordFirstPublication() {
+        if (!publicationHistoryUnknown && firstPublishedAt == null && productStatus == ProductStatus.ACTIVE) {
+            firstPublishedAt = java.time.Instant.now();
+        }
+    }
 
     @Id
     @GeneratedValue(strategy = GenerationType.IDENTITY)
     @Positive
```
- [src/main/java/com/example/demo/catalog/repository/ProductRepository.java](#file-010) — Batch tải product cùng shop để hydrate trang, tránh truy cập lazy theo từng card.

<a id="file-010"></a>
## src/main/java/com/example/demo/catalog/repository/ProductRepository.java

**2. Catalog, reviews & wishlist · modified · +2/−0**

Batch tải product cùng shop để hydrate trang, tránh truy cập lazy theo từng card.

```diff
diff --git a/src/main/java/com/example/demo/catalog/repository/ProductRepository.java b/src/main/java/com/example/demo/catalog/repository/ProductRepository.java
--- a/src/main/java/com/example/demo/catalog/repository/ProductRepository.java
+++ b/src/main/java/com/example/demo/catalog/repository/ProductRepository.java
@@ -13,8 +13,10 @@
 import org.springframework.data.jpa.repository.Query;
 import org.springframework.data.repository.query.Param;
 
 public interface ProductRepository extends JpaRepository<Product, Long> {
+    @EntityGraph(attributePaths="shop")
+    List<Product> findByIdIn(List<Long> ids);
     @Query("SELECT p.shop.id AS id, COUNT(p) AS count FROM Product p " +
         "WHERE p.shop.id IN :shopIds AND p.productStatus = :productStatus " +
         "AND p.shop.shopStatus = :shopStatus GROUP BY p.shop.id")
     List<EntityCount> countProductsByShopIds(@Param("shopIds") List<Long> shopIds,
```
- [src/main/java/com/example/demo/catalog/repository/ProductVariantRepository.java](#file-011) — Repository variant/inventory dùng cho hydration và availability; xem diff để phân biệt thay đổi định dạng nhỏ.

<a id="file-011"></a>
## src/main/java/com/example/demo/catalog/repository/ProductVariantRepository.java

**2. Catalog, reviews & wishlist · modified · +1/−0**

Repository variant/inventory dùng cho hydration và availability; xem diff để phân biệt thay đổi định dạng nhỏ.

```diff
diff --git a/src/main/java/com/example/demo/catalog/repository/ProductVariantRepository.java b/src/main/java/com/example/demo/catalog/repository/ProductVariantRepository.java
--- a/src/main/java/com/example/demo/catalog/repository/ProductVariantRepository.java
+++ b/src/main/java/com/example/demo/catalog/repository/ProductVariantRepository.java
@@ -13,8 +13,9 @@
 import org.springframework.data.jpa.repository.Query;
 import org.springframework.data.repository.query.Param;
 
 public interface ProductVariantRepository extends JpaRepository<ProductVariant, Long> {
+
     @Lock(LockModeType.PESSIMISTIC_WRITE)
     @Query("SELECT inventory FROM Inventory inventory WHERE inventory.productVariant.id = :variantId")
     Optional<Inventory> findInventoryForUpdateByProductVariantId(@Param("variantId") Long variantId);
```
- [src/main/java/com/example/demo/catalog/repository/query/ProductQueryRepository.java](#file-012) — SQL lọc và aggregate trước pagination; cùng variant thỏa giá/tồn kho; MIN giá phù hợp, rating, review count, completed sales; truy vấn count cùng điều kiện.

<a id="file-012"></a>
## src/main/java/com/example/demo/catalog/repository/query/ProductQueryRepository.java

**2. Catalog, reviews & wishlist · new · +137/−0**

SQL lọc và aggregate trước pagination; cùng variant thỏa giá/tồn kho; MIN giá phù hợp, rating, review count, completed sales; truy vấn count cùng điều kiện.

```diff
diff --git a/src/main/java/com/example/demo/catalog/repository/query/ProductQueryRepository.java b/src/main/java/com/example/demo/catalog/repository/query/ProductQueryRepository.java
new file mode 100644
--- /dev/null
+++ b/src/main/java/com/example/demo/catalog/repository/query/ProductQueryRepository.java
@@ -0,0 +1,137 @@
+package com.example.demo.catalog.repository.query;
+
+import com.example.demo.catalog.dto.request.ProductFilter;
+
+import jakarta.persistence.*;
+
+import org.springframework.data.domain.*;
+import org.springframework.stereotype.Repository;
+
+import java.util.*;
+
+/** Independent correlated aggregates prevent multiplication across variants, sales and reviews. */
+@Repository
+public class ProductQueryRepository {
+    @PersistenceContext private EntityManager em;
+
+    public record Row(long productId, long rootId) {}
+
+    public Page<Row> page(ProductFilter f, Pageable pageable, Long shopId, Long wishlistUserId) {
+        f.validate();
+        var args = new LinkedHashMap<String, Object>();
+        String variants =
+                "v.product_id=p.id and v.selling_price is not null and v.selling_price>=0";
+        if (f.getMinPrice() != null) {
+            variants += " and v.selling_price>=:minPrice";
+            args.put("minPrice", f.getMinPrice());
+        }
+        if (f.getMaxPrice() != null) {
+            variants += " and v.selling_price<=:maxPrice";
+            args.put("maxPrice", f.getMaxPrice());
+        }
+        if (Boolean.TRUE.equals(f.getInStock()))
+            variants +=
+                    " and exists(select 1 from inventories i where i.product_variant_id=v.id and"
+                        + " greatest(i.on_hand_quantity-coalesce(i.reserved_quantity,0),0)>0)";
+        String price =
+                "(select min(v.selling_price) from product_variants v where " + variants + ")";
+        String rating =
+                "(select avg(r.rating) from reviews r join order_items oi on oi.id=r.order_item_id"
+                    + " join product_variants rv on rv.id=oi.product_variant_id where"
+                    + " rv.product_id=p.id)";
+        String reviews =
+                "(select count(*) from reviews r join order_items oi on oi.id=r.order_item_id join"
+                    + " product_variants rv on rv.id=oi.product_variant_id where"
+                    + " rv.product_id=p.id)";
+        String sales =
+                "coalesce((select sum(oi.quantity) from order_items oi join orders o on"
+                    + " o.id=oi.order_id join product_variants sv on sv.id=oi.product_variant_id"
+                    + " where sv.product_id=p.id and o.order_status='COMPLETED'),0)";
+        boolean wish = wishlistUserId != null;
+        String from =
+                wish
+                        ? " from wishlist w join products p on p.id=w.product_id join shops s on"
+                              + " s.id=p.shop_id where w.user_id=:userId"
+                        : " from products p join shops s on s.id=p.shop_id where"
+                              + " p.product_status='ACTIVE' and s.shop_status='ACTIVE'";
+        if (wish) args.put("userId", wishlistUserId);
+        if (shopId != null) {
+            from += " and p.shop_id=:shopId";
+            args.put("shopId", shopId);
+        }
+        if (f.getMinPrice() != null
+                || f.getMaxPrice() != null
+                || Boolean.TRUE.equals(f.getInStock()))
+            from += " and exists(select 1 from product_variants v where " + variants + ")";
+        if (f.getMinRating() != null) {
+            from += " and " + rating + ">=:minRating";
+            args.put("minRating", f.getMinRating());
+        }
+        var aliases = new HashMap<String, String>();
+        aliases.put("id", wish ? "w.id" : "p.id");
+        aliases.put("product.id", "p.id");
+        aliases.put("productName", "p.product_name");
+        aliases.put("product.productName", "p.product_name");
+        aliases.put("addedAt", "w.added_at");
+        aliases.put("price", price);
+        aliases.put("rating", rating);
+        aliases.put("reviewCount", reviews);
+        aliases.put("soldCount", sales);
+        aliases.put("firstPublishedAt", "p.first_published_at");
+        var order = new ArrayList<String>();
+        var used = new HashSet<String>();
+        boolean ratingSort = pageable.getSort().getOrderFor("rating") != null;
+        for (var o : pageable.getSort()) {
+            String key = o.getProperty();
+            if (ratingSort && key.equals("reviewCount")) {
+                if (o.isAscending())
+                    throw new com.example.demo.common.exception.BusinessValidationException(
+                            "Rating requires reviewCount DESC");
+                continue;
+            }
+            if (!used.add(key)) continue;
+            String expression = aliases.get(key);
+            if (expression == null)
+                throw new com.example.demo.common.exception.BusinessValidationException(
+                        "Unsupported sort: " + key);
+            order.add(
+                    expression
+                            + (o.isAscending() ? " asc" : " desc")
+                            + ((key.equals("price")
+                                            || key.equals("rating")
+                                            || key.equals("firstPublishedAt"))
+                                    ? " nulls last"
+                                    : ""));
+            if (key.equals("rating")) {
+                order.add(reviews + " desc");
+                used.add("reviewCount");
+            }
+        }
+        // Newest's explicit tie-breaker overrides the shared default unless the client requested an
+        // ID.
+        if (pageable.getSort().getOrderFor("firstPublishedAt") != null
+                && pageable.getSort().getOrderFor("id") == null)
+            order.add((wish ? "w.id" : "p.id") + " desc");
+        if (order.isEmpty()) order.add((wish ? "w.id" : "p.id") + " desc");
+        String sql =
+                "select p.id,"
+                        + (wish ? "w.id" : "p.id")
+                        + from
+                        + " order by "
+                        + String.join(",", order);
+        Query query = em.createNativeQuery(sql + " offset :pageOffset limit :pageSize");
+        args.forEach(query::setParameter);
+        query.setParameter("pageOffset", pageable.getOffset())
+                .setParameter("pageSize", pageable.getPageSize());
+        @SuppressWarnings("unchecked")
+        List<Object[]> rows = query.getResultList();
+        Query count = em.createNativeQuery("select count(*)" + from);
+        args.forEach(count::setParameter);
+        return new PageImpl<>(
+                rows.stream()
+                        .map(x -> new Row(((Number) x[0]).longValue(), ((Number) x[1]).longValue()))
+                        .toList(),
+                pageable,
+                ((Number) count.getSingleResult()).longValue());
+    }
+}
```
- [src/main/java/com/example/demo/catalog/service/ProductService.java](#file-013) — Bổ sung contract list có ProductFilter, giữ các method trước để tương thích caller.

<a id="file-013"></a>
## src/main/java/com/example/demo/catalog/service/ProductService.java

**2. Catalog, reviews & wishlist · modified · +2/−0**

Bổ sung contract list có ProductFilter, giữ các method trước để tương thích caller.

```diff
diff --git a/src/main/java/com/example/demo/catalog/service/ProductService.java b/src/main/java/com/example/demo/catalog/service/ProductService.java
--- a/src/main/java/com/example/demo/catalog/service/ProductService.java
+++ b/src/main/java/com/example/demo/catalog/service/ProductService.java
@@ -10,8 +10,10 @@
 
 public interface ProductService {
     PageResponse<ProductCardResponse> getProductsForShop(Long shopId, Pageable pageable);
     PageResponse<ProductCardResponse> getProducts(Pageable pageable);
+    PageResponse<ProductCardResponse> getProducts(Pageable pageable, com.example.demo.catalog.dto.request.ProductFilter filter);
+    PageResponse<ProductCardResponse> getProductsForShop(Long shopId, Pageable pageable, com.example.demo.catalog.dto.request.ProductFilter filter);
     ProductDetailResponse getProduct(Long productId);
     Product getProductEntity(Long productId);
     ProductCardResponse getProductCard(Product product);
     List<ProductCardResponse> getProductCards(List<Product> products);
```
- [src/main/java/com/example/demo/catalog/service/impl/ProductServiceImpl.java](#file-014) — Điều phối query chọn trang ID trước, batch hydrate và map card theo thứ tự database.

<a id="file-014"></a>
## src/main/java/com/example/demo/catalog/service/impl/ProductServiceImpl.java

**2. Catalog, reviews & wishlist · modified · +31/−0**

Điều phối query chọn trang ID trước, batch hydrate và map card theo thứ tự database.

```diff
diff --git a/src/main/java/com/example/demo/catalog/service/impl/ProductServiceImpl.java b/src/main/java/com/example/demo/catalog/service/impl/ProductServiceImpl.java
--- a/src/main/java/com/example/demo/catalog/service/impl/ProductServiceImpl.java
+++ b/src/main/java/com/example/demo/catalog/service/impl/ProductServiceImpl.java
@@ -96,8 +96,39 @@
         );
         return toProductPage(products);
     }
 
+    @org.springframework.beans.factory.annotation.Autowired
+    private com.example.demo.catalog.repository.query.ProductQueryRepository productQueries;
+
+    @Override
+    @Transactional(readOnly = true)
+    public PageResponse<ProductCardResponse> getProducts(
+            Pageable pageable, com.example.demo.catalog.dto.request.ProductFilter filter) {
+        return filteredProducts(null, pageable, filter);
+    }
+
+    @Override
+    @Transactional(readOnly = true)
+    public PageResponse<ProductCardResponse> getProductsForShop(
+            Long shopId,
+            Pageable pageable,
+            com.example.demo.catalog.dto.request.ProductFilter filter) {
+        shopService.getShopEntity(shopId);
+        return filteredProducts(shopId, pageable, filter);
+    }
+
+    private PageResponse<ProductCardResponse> filteredProducts(
+            Long shopId,
+            Pageable pageable,
+            com.example.demo.catalog.dto.request.ProductFilter filter) {
+        var page=productQueries.page(filter,pageable,shopId,null);
+        var ids=page.stream().map(com.example.demo.catalog.repository.query.ProductQueryRepository.Row::productId).toList();
+        var products=productRepository.findAllById(ids).stream().collect(Collectors.toMap(Product::getId,p->p));
+        var cards=getProductCards(ids.stream().map(products::get).toList());
+        return PageConverter.toResponse(page,cards);
+    }
+
     private PageResponse<ProductCardResponse> toProductPage(Page<Product> products) {
         Map<Long, ProductCardResponse> cards = getProductCards(products.getContent()).stream()
             .collect(Collectors.toMap(ProductCardResponse::getId, card -> card));
         return PageConverter.toResponse(products.map(product -> cards.get(product.getId())));
```
- [src/main/java/com/example/demo/engagement/controller/FollowedShopController.java](#file-020) — Bind DTO filter, validate raw parameters, chuẩn hóa sort và gọi service. Giữ authorization/ownership hiện có; search/category không nằm trong scope.

<a id="file-020"></a>
## src/main/java/com/example/demo/engagement/controller/FollowedShopController.java

**2. Catalog, reviews & wishlist · modified · +8/−4**

Bind DTO filter, validate raw parameters, chuẩn hóa sort và gọi service. Giữ authorization/ownership hiện có; search/category không nằm trong scope.

```diff
diff --git a/src/main/java/com/example/demo/engagement/controller/FollowedShopController.java b/src/main/java/com/example/demo/engagement/controller/FollowedShopController.java
--- a/src/main/java/com/example/demo/engagement/controller/FollowedShopController.java
+++ b/src/main/java/com/example/demo/engagement/controller/FollowedShopController.java
@@ -39,12 +39,16 @@
     }
 
     @GetMapping
     public ResponseEntity<PageResponse<ShopSummaryResponse>> getFollowedShops(
-        @AuthenticationPrincipal Jwt jwt,
-        @PageableDefault(size = 20, sort = "followedAt", direction = Sort.Direction.DESC) Pageable pageable,
-        @RequestParam MultiValueMap<String, String> parameters
-    ) {
+            @AuthenticationPrincipal Jwt jwt,
+            @PageableDefault(size = 20, sort = "followedAt", direction = Sort.Direction.DESC)
+                    Pageable pageable,
+            @RequestParam MultiValueMap<String, String> parameters) {
+        com.example.demo.common.validation.FilterParameters.validate(
+                parameters,
+                com.example.demo.common.validation.FilterParameters.allowed(),
+                java.util.Set.of("sort"));
         Long userId = JwtUtils.getUserId(jwt);
         PageResponse<ShopSummaryResponse> shopResponses = userShopFollowService.getFollowedShops(
             userId, PaginationSupport.prepare(pageable, SORT_FIELDS, parameters)
         );
```
- [src/main/java/com/example/demo/engagement/controller/ProductReviewController.java](#file-021) — Bind DTO filter, validate raw parameters, chuẩn hóa sort và gọi service. Giữ authorization/ownership hiện có; search/category không nằm trong scope.

<a id="file-021"></a>
## src/main/java/com/example/demo/engagement/controller/ProductReviewController.java

**2. Catalog, reviews & wishlist · modified · +24/−5**

Bind DTO filter, validate raw parameters, chuẩn hóa sort và gọi service. Giữ authorization/ownership hiện có; search/category không nằm trong scope.

```diff
diff --git a/src/main/java/com/example/demo/engagement/controller/ProductReviewController.java b/src/main/java/com/example/demo/engagement/controller/ProductReviewController.java
--- a/src/main/java/com/example/demo/engagement/controller/ProductReviewController.java
+++ b/src/main/java/com/example/demo/engagement/controller/ProductReviewController.java
@@ -29,16 +29,35 @@
     public ProductReviewController(ReviewService reviewService) {
         this.reviewService = reviewService;
     }
 
+    @GetMapping("/statistics")
+    public ResponseEntity<com.example.demo.engagement.dto.response.ReviewStatisticsResponse> statistics(@PathVariable Long productId, @RequestParam MultiValueMap<String,String> parameters){
+        com.example.demo.common.validation.FilterParameters.validate(parameters,java.util.Set.of(),java.util.Set.of());
+        return ResponseEntity.ok(reviewService.getStatistics(productId));
+    }
+
     @GetMapping
     public ResponseEntity<PageResponse<ReviewResponse>> getProductReviews(
-        @PathVariable Long productId,
-        @PageableDefault(size = 20, sort = "createdAt", direction = Sort.Direction.DESC) Pageable pageable,
-        @RequestParam MultiValueMap<String, String> parameters
-    ) {
+            @PathVariable Long productId,
+            @jakarta.validation.Valid @org.springframework.web.bind.annotation.ModelAttribute
+                    com.example.demo.engagement.dto.request.ReviewFilter filter,
+            @PageableDefault(size = 20, sort = "createdAt", direction = Sort.Direction.DESC)
+                    Pageable pageable,
+            @RequestParam MultiValueMap<String, String> parameters) {
+        com.example.demo.common.validation.FilterParameters.validate(
+                parameters,
+                com.example.demo.common.validation.FilterParameters.allowed(
+                        "rating",
+                        "variantId",
+                        "hasImages",
+                        "hasComment",
+                        "createdFrom",
+                        "createdTo"),
+                java.util.Set.of("sort", "rating"));
+        pageable=com.example.demo.common.pagination.SortPolicy.review(pageable,parameters);
         PageResponse<ReviewResponse> reviews = reviewService.getReviewsForProduct(
-            productId, PaginationSupport.prepare(pageable, SORT_FIELDS, parameters)
+            productId, PaginationSupport.prepare(pageable, SORT_FIELDS, parameters), filter
         );
         return ResponseEntity.ok(reviews);
     }
 }
```
- [src/main/java/com/example/demo/engagement/controller/WishlistController.java](#file-022) — Bind DTO filter, validate raw parameters, chuẩn hóa sort và gọi service. Giữ authorization/ownership hiện có; search/category không nằm trong scope.

<a id="file-022"></a>
## src/main/java/com/example/demo/engagement/controller/WishlistController.java

**2. Catalog, reviews & wishlist · modified · +36/−10**

Bind DTO filter, validate raw parameters, chuẩn hóa sort và gọi service. Giữ authorization/ownership hiện có; search/category không nằm trong scope.

```diff
diff --git a/src/main/java/com/example/demo/engagement/controller/WishlistController.java b/src/main/java/com/example/demo/engagement/controller/WishlistController.java
--- a/src/main/java/com/example/demo/engagement/controller/WishlistController.java
+++ b/src/main/java/com/example/demo/engagement/controller/WishlistController.java
@@ -26,27 +26,53 @@
 @RequestMapping("/api/me/wishlist")
 @PreAuthorize("hasAuthority('WISHLIST_MANAGE')")
 public class WishlistController {
 
-    private static final Map<String, String> SORT_FIELDS = Map.of(
-        "id", "product.id", "addedAt", "addedAt", "productName", "product.productName"
-    );
+    private static final Map<String, String> SORT_FIELDS =
+            Map.of(
+                    "id",
+                    "product.id",
+                    "addedAt",
+                    "addedAt",
+                    "productName",
+                    "product.productName",
+                    "price",
+                    "price",
+                    "rating",
+                    "rating",
+                    "soldCount",
+                    "soldCount",
+                    "reviewCount",
+                    "reviewCount",
+                    "firstPublishedAt",
+                    "firstPublishedAt");
 
     private final WishlistService wishlistService;
 
     public WishlistController(WishlistService wishlistService) {
         this.wishlistService = wishlistService;
     }
 
     @GetMapping
-    public ResponseEntity<PageResponse<ProductCardResponse>> getWishlist(
-        @AuthenticationPrincipal Jwt jwt,
-        @PageableDefault(size = 20, sort = "addedAt", direction = Sort.Direction.DESC) Pageable pageable,
-        @RequestParam MultiValueMap<String, String> parameters
-    ) {
+    public ResponseEntity<
+                    PageResponse<com.example.demo.engagement.dto.response.WishlistProductResponse>>
+            getWishlist(
+                    @AuthenticationPrincipal Jwt jwt,
+                    @jakarta.validation.Valid
+                            @org.springframework.web.bind.annotation.ModelAttribute
+                            com.example.demo.catalog.dto.request.ProductFilter filter,
+                    @PageableDefault(size = 20, sort = "addedAt", direction = Sort.Direction.DESC)
+                            Pageable pageable,
+                    @RequestParam MultiValueMap<String, String> parameters) {
         Long userId = JwtUtils.getUserId(jwt);
-        PageResponse<ProductCardResponse> responses = wishlistService.getWishlist(
-            userId, PaginationSupport.prepare(pageable, SORT_FIELDS, parameters)
+        com.example.demo.common.validation.FilterParameters.validate(
+                parameters,
+                com.example.demo.common.validation.FilterParameters.allowed(
+                        "minPrice", "maxPrice", "minRating", "inStock"),
+                java.util.Set.of("sort"));
+        filter.validate();
+        PageResponse<com.example.demo.engagement.dto.response.WishlistProductResponse> responses = wishlistService.getWishlist(
+            userId, PaginationSupport.prepare(pageable, SORT_FIELDS, parameters), filter
         );
         return ResponseEntity.ok(responses);
     }
```
- [src/main/java/com/example/demo/engagement/converter/ReviewConverter.java](#file-023) — Map variantId từ order item variant, giữ tên/options snapshot.

<a id="file-023"></a>
## src/main/java/com/example/demo/engagement/converter/ReviewConverter.java

**2. Catalog, reviews & wishlist · modified · +1/−1**

Map variantId từ order item variant, giữ tên/options snapshot.

```diff
diff --git a/src/main/java/com/example/demo/engagement/converter/ReviewConverter.java b/src/main/java/com/example/demo/engagement/converter/ReviewConverter.java
--- a/src/main/java/com/example/demo/engagement/converter/ReviewConverter.java
+++ b/src/main/java/com/example/demo/engagement/converter/ReviewConverter.java
@@ -48,9 +48,9 @@
                 .productName(orderItem.getProductNameSnapshot())
                 .variantOptions(orderItem.getVariantOptionsSnapshot());
             ProductVariant variant = orderItem.getProductVariant();
             if (variant != null && variant.getProduct() != null) {
-                reviewResponseBuilder.productId(variant.getProduct().getId());
+                reviewResponseBuilder.productId(variant.getProduct().getId()).variantId(variant.getId());
             }
         }
         return reviewResponseBuilder.build();
     }
```
- [src/main/java/com/example/demo/engagement/dto/request/ReviewFilter.java](#file-024) — DTO nhiều mức rating, variant, ảnh/comment và ngày; boolean ba trạng thái.

<a id="file-024"></a>
## src/main/java/com/example/demo/engagement/dto/request/ReviewFilter.java

**2. Catalog, reviews & wishlist · new · +30/−0**

DTO nhiều mức rating, variant, ảnh/comment và ngày; boolean ba trạng thái.

```diff
diff --git a/src/main/java/com/example/demo/engagement/dto/request/ReviewFilter.java b/src/main/java/com/example/demo/engagement/dto/request/ReviewFilter.java
new file mode 100644
--- /dev/null
+++ b/src/main/java/com/example/demo/engagement/dto/request/ReviewFilter.java
@@ -0,0 +1,30 @@
+package com.example.demo.engagement.dto.request;
+
+import com.example.demo.common.validation.FilterParameters;
+
+import jakarta.validation.constraints.*;
+
+import lombok.Data;
+
+import java.time.LocalDate;
+import java.util.*;
+
+@Data
+public class ReviewFilter {
+    private Set<@Min(1) @Max(5) Integer> rating = new LinkedHashSet<>();
+    @Positive private Long variantId;
+    private Boolean hasImages;
+    private Boolean hasComment;
+
+    @org.springframework.format.annotation.DateTimeFormat(
+            iso = org.springframework.format.annotation.DateTimeFormat.ISO.DATE)
+    private LocalDate createdFrom;
+
+    @org.springframework.format.annotation.DateTimeFormat(
+            iso = org.springframework.format.annotation.DateTimeFormat.ISO.DATE)
+    private LocalDate createdTo;
+
+    public void validate() {
+        FilterParameters.dates(createdFrom, createdTo);
+    }
+}
```
- [src/main/java/com/example/demo/engagement/dto/response/ReviewResponse.java](#file-025) — Thêm variantId để client chọn/filter variant chính xác.

<a id="file-025"></a>
## src/main/java/com/example/demo/engagement/dto/response/ReviewResponse.java

**2. Catalog, reviews & wishlist · modified · +1/−0**

Thêm variantId để client chọn/filter variant chính xác.

```diff
diff --git a/src/main/java/com/example/demo/engagement/dto/response/ReviewResponse.java b/src/main/java/com/example/demo/engagement/dto/response/ReviewResponse.java
--- a/src/main/java/com/example/demo/engagement/dto/response/ReviewResponse.java
+++ b/src/main/java/com/example/demo/engagement/dto/response/ReviewResponse.java
@@ -24,8 +24,9 @@
     private Long orderItemId;
     private Long userId;
     private UserSummaryResponse author;
     private Long productId;
+    private Long variantId;
     private String productName;
     private String variantOptions;
     private List<Long> imageIds;
 }
```
- [src/main/java/com/example/demo/engagement/dto/response/ReviewStatisticsResponse.java](#file-026) — DTO reviewCount, averageRating, ratingCounts, reviewsWithImagesCount và reviewed variants.

<a id="file-026"></a>
## src/main/java/com/example/demo/engagement/dto/response/ReviewStatisticsResponse.java

**2. Catalog, reviews & wishlist · new · +12/−0**

DTO reviewCount, averageRating, ratingCounts, reviewsWithImagesCount và reviewed variants.

```diff
diff --git a/src/main/java/com/example/demo/engagement/dto/response/ReviewStatisticsResponse.java b/src/main/java/com/example/demo/engagement/dto/response/ReviewStatisticsResponse.java
new file mode 100644
--- /dev/null
+++ b/src/main/java/com/example/demo/engagement/dto/response/ReviewStatisticsResponse.java
@@ -0,0 +1,12 @@
+package com.example.demo.engagement.dto.response;
+
+import java.util.*;
+
+public record ReviewStatisticsResponse(
+        long reviewCount,
+        double averageRating,
+        Map<Integer, Long> ratingCounts,
+        long reviewsWithImagesCount,
+        List<VariantCount> variants) {
+    public record VariantCount(Long variantId, long reviewCount) {}
+}
```
- [src/main/java/com/example/demo/engagement/dto/response/WishlistProductResponse.java](#file-027) — Wishlist card bổ sung purchasable và unavailabilityReasons; không thay card catalog thông thường.

<a id="file-027"></a>
## src/main/java/com/example/demo/engagement/dto/response/WishlistProductResponse.java

**2. Catalog, reviews & wishlist · new · +17/−0**

Wishlist card bổ sung purchasable và unavailabilityReasons; không thay card catalog thông thường.

```diff
diff --git a/src/main/java/com/example/demo/engagement/dto/response/WishlistProductResponse.java b/src/main/java/com/example/demo/engagement/dto/response/WishlistProductResponse.java
new file mode 100644
--- /dev/null
+++ b/src/main/java/com/example/demo/engagement/dto/response/WishlistProductResponse.java
@@ -0,0 +1,17 @@
+package com.example.demo.engagement.dto.response;
+
+import com.example.demo.catalog.dto.response.ProductCardResponse;
+
+import lombok.*;
+import lombok.experimental.SuperBuilder;
+
+import java.util.List;
+
+@Getter
+@Setter
+@SuperBuilder
+@NoArgsConstructor
+public class WishlistProductResponse extends ProductCardResponse {
+    private boolean purchasable;
+    private List<String> unavailabilityReasons;
+}
```
- [src/main/java/com/example/demo/engagement/repository/ReviewRepository.java](#file-028) — Thực thi Specifications; fetch graph cho to-one và batch ảnh sau root paging.

<a id="file-028"></a>
## src/main/java/com/example/demo/engagement/repository/ReviewRepository.java

**2. Catalog, reviews & wishlist · modified · +5/−1**

Thực thi Specifications; fetch graph cho to-one và batch ảnh sau root paging.

```diff
diff --git a/src/main/java/com/example/demo/engagement/repository/ReviewRepository.java b/src/main/java/com/example/demo/engagement/repository/ReviewRepository.java
--- a/src/main/java/com/example/demo/engagement/repository/ReviewRepository.java
+++ b/src/main/java/com/example/demo/engagement/repository/ReviewRepository.java
@@ -11,9 +11,13 @@
 import org.springframework.data.jpa.repository.Lock;
 import org.springframework.data.jpa.repository.Query;
 import org.springframework.data.repository.query.Param;
 
-public interface ReviewRepository extends JpaRepository<Review, Long> {
+public interface ReviewRepository extends JpaRepository<Review, Long>, org.springframework.data.jpa.repository.JpaSpecificationExecutor<Review> {
+    @Override
+    @EntityGraph(attributePaths={"user","orderItem.productVariant.product"})
+    Page<Review> findAll(org.springframework.data.jpa.domain.Specification<Review> spec, Pageable pageable);
+
     @Query("SELECT r.orderItem.productVariant.product.id AS id, AVG(r.rating) AS rating, " +
         "COUNT(r) AS count FROM Review r WHERE r.orderItem.productVariant.product.id IN :ids " +
         "GROUP BY r.orderItem.productVariant.product.id")
     List<RatingStatistics> findProductStatistics(@Param("ids") List<Long> ids);
```
- [src/main/java/com/example/demo/engagement/repository/query/ReviewQueryRepository.java](#file-029) — Kiểm tra variant thuộc product; aggregate thống kê toàn product và variant counts trong repository của domain.

<a id="file-029"></a>
## src/main/java/com/example/demo/engagement/repository/query/ReviewQueryRepository.java

**2. Catalog, reviews & wishlist · new · +75/−0**

Kiểm tra variant thuộc product; aggregate thống kê toàn product và variant counts trong repository của domain.

```diff
diff --git a/src/main/java/com/example/demo/engagement/repository/query/ReviewQueryRepository.java b/src/main/java/com/example/demo/engagement/repository/query/ReviewQueryRepository.java
new file mode 100644
--- /dev/null
+++ b/src/main/java/com/example/demo/engagement/repository/query/ReviewQueryRepository.java
@@ -0,0 +1,75 @@
+package com.example.demo.engagement.repository.query;
+
+import jakarta.persistence.*;
+
+import org.springframework.stereotype.Repository;
+
+@Repository
+public class ReviewQueryRepository {
+    @PersistenceContext private EntityManager em;
+
+    public void validateVariant(Long productId, Long variantId) {
+        if (variantId != null) {
+            var ids =
+                    em.createQuery(
+                                    "select v.product.id from ProductVariant v where v.id=:id",
+                                    Long.class)
+                            .setParameter("id", variantId)
+                            .getResultList();
+            if (!ids.isEmpty() && !ids.getFirst().equals(productId))
+                throw new com.example.demo.common.exception.FilterValidationException(
+                        "variantId", "Variant does not belong to product");
+        }
+    }
+
+    public com.example.demo.engagement.dto.response.ReviewStatisticsResponse statistics(
+            Long productId) {
+
+        var counts = new java.util.LinkedHashMap<Integer, Long>();
+        for (int i = 1; i <= 5; i++) counts.put(i, 0L);
+        var rows =
+                em.createQuery(
+                                "select r.rating,count(r) from Review r where"
+                                        + " r.orderItem.productVariant.product.id=:id group by"
+                                        + " r.rating",
+                                Object[].class)
+                        .setParameter("id", productId)
+                        .getResultList();
+        long total = 0, stars = 0;
+        for (var row : rows) {
+            int rating = ((Number) row[0]).intValue();
+            long count = ((Number) row[1]).longValue();
+            counts.put(rating, count);
+            total += count;
+            stars += rating * count;
+        }
+        long images =
+                em.createQuery(
+                                "select count(r) from Review r where"
+                                    + " r.orderItem.productVariant.product.id=:id and r.images is"
+                                    + " not empty",
+                                Long.class)
+                        .setParameter("id", productId)
+                        .getSingleResult();
+        var variants =
+                em
+                        .createQuery(
+                                "select r.orderItem.productVariant.id,count(r) from Review r where"
+                                        + " r.orderItem.productVariant.product.id=:id group by"
+                                        + " r.orderItem.productVariant.id order by"
+                                        + " r.orderItem.productVariant.id",
+                                Object[].class)
+                        .setParameter("id", productId)
+                        .getResultList()
+                        .stream()
+                        .map(
+                                x ->
+                                        new com.example.demo.engagement.dto.response
+                                                .ReviewStatisticsResponse.VariantCount(
+                                                ((Number) x[0]).longValue(),
+                                                ((Number) x[1]).longValue()))
+                        .toList();
+        return new com.example.demo.engagement.dto.response.ReviewStatisticsResponse(
+                total, total == 0 ? 0.0 : (double) stars / total, counts, images, variants);
+    }
+}
```
- [src/main/java/com/example/demo/engagement/repository/query/ReviewSpecifications.java](#file-030) — Predicate scoped theo product; rating OR, groups AND, ảnh/comment và date filtering không nhân bản review.

<a id="file-030"></a>
## src/main/java/com/example/demo/engagement/repository/query/ReviewSpecifications.java

**2. Catalog, reviews & wishlist · new · +56/−0**

Predicate scoped theo product; rating OR, groups AND, ảnh/comment và date filtering không nhân bản review.

```diff
diff --git a/src/main/java/com/example/demo/engagement/repository/query/ReviewSpecifications.java b/src/main/java/com/example/demo/engagement/repository/query/ReviewSpecifications.java
new file mode 100644
--- /dev/null
+++ b/src/main/java/com/example/demo/engagement/repository/query/ReviewSpecifications.java
@@ -0,0 +1,56 @@
+package com.example.demo.engagement.repository.query;
+
+import com.example.demo.common.validation.FilterParameters;
+import com.example.demo.engagement.dto.request.ReviewFilter;
+import com.example.demo.engagement.entity.Review;
+
+import jakarta.persistence.criteria.Predicate;
+
+import org.springframework.data.jpa.domain.Specification;
+
+import java.util.*;
+
+public final class ReviewSpecifications {
+    private ReviewSpecifications() {}
+
+    public static Specification<Review> scoped(Long productId, ReviewFilter f) {
+        return (r, q, b) -> {
+            var p = new ArrayList<Predicate>();
+            p.add(
+                    b.equal(
+                            r.get("orderItem").get("productVariant").get("product").get("id"),
+                            productId));
+            if (!f.getRating().isEmpty()) p.add(r.get("rating").in(f.getRating()));
+            if (f.getVariantId() != null)
+                p.add(
+                        b.equal(
+                                r.get("orderItem").get("productVariant").get("id"),
+                                f.getVariantId()));
+            if (f.getHasImages() != null)
+                p.add(
+                        f.getHasImages()
+                                ? b.isNotEmpty(r.get("images"))
+                                : b.isEmpty(r.get("images")));
+            var comment =
+                    b.and(
+                            b.isNotNull(r.get("comment")),
+                            b.notEqual(
+                                    b.function(
+                                            "regexp_replace",
+                                            String.class,
+                                            r.get("comment"),
+                                            b.literal("[[:space:]]"),
+                                            b.literal(""),
+                                            b.literal("g")),
+                                    ""));
+            if (f.getHasComment() != null) p.add(f.getHasComment() ? comment : b.not(comment));
+            if (f.getCreatedFrom() != null)
+                p.add(
+                        b.greaterThanOrEqualTo(
+                                r.get("createdAt"), FilterParameters.start(f.getCreatedFrom())));
+            if (f.getCreatedTo() != null)
+                p.add(b.lessThan(r.get("createdAt"), FilterParameters.end(f.getCreatedTo())));
+            return b.and(p.toArray(Predicate[]::new));
+        };
+    }
+}
```
- [src/main/java/com/example/demo/engagement/service/ReviewService.java](#file-031) — Contract review page có filter và thống kê riêng.

<a id="file-031"></a>
## src/main/java/com/example/demo/engagement/service/ReviewService.java

**2. Catalog, reviews & wishlist · modified · +3/−0**

Contract review page có filter và thống kê riêng.

```diff
diff --git a/src/main/java/com/example/demo/engagement/service/ReviewService.java b/src/main/java/com/example/demo/engagement/service/ReviewService.java
--- a/src/main/java/com/example/demo/engagement/service/ReviewService.java
+++ b/src/main/java/com/example/demo/engagement/service/ReviewService.java
@@ -6,8 +6,11 @@
 import org.springframework.data.domain.Pageable;
 
 public interface ReviewService {
     PageResponse<ReviewResponse> getReviewsForProduct(Long productId, Pageable pageable);
+
+    PageResponse<ReviewResponse> getReviewsForProduct(Long productId, org.springframework.data.domain.Pageable pageable, com.example.demo.engagement.dto.request.ReviewFilter filter);
+    com.example.demo.engagement.dto.response.ReviewStatisticsResponse getStatistics(Long productId);
 
     ReviewResponse createReview(
         Long userId,
         Long orderId,
```
- [src/main/java/com/example/demo/engagement/service/WishlistService.java](#file-032) — Contract wishlist có ProductFilter và response availability riêng.

<a id="file-032"></a>
## src/main/java/com/example/demo/engagement/service/WishlistService.java

**2. Catalog, reviews & wishlist · modified · +2/−0**

Contract wishlist có ProductFilter và response availability riêng.

```diff
diff --git a/src/main/java/com/example/demo/engagement/service/WishlistService.java b/src/main/java/com/example/demo/engagement/service/WishlistService.java
--- a/src/main/java/com/example/demo/engagement/service/WishlistService.java
+++ b/src/main/java/com/example/demo/engagement/service/WishlistService.java
@@ -6,8 +6,10 @@
 
 public interface WishlistService {
     PageResponse<ProductCardResponse> getWishlist(Long userId, Pageable pageable);
 
+    PageResponse<com.example.demo.engagement.dto.response.WishlistProductResponse> getWishlist(Long userId, Pageable pageable, com.example.demo.catalog.dto.request.ProductFilter filter);
+
     ProductCardResponse addProduct(Long userId, Long productId);
 
     void removeProduct(Long userId, Long productId);
 }
```
- [src/main/java/com/example/demo/engagement/service/impl/ReviewServiceImpl.java](#file-033) — Kiểm tra product visibility, điều phối specification/query repository, hydrate ảnh cho trang và map DTO.

<a id="file-033"></a>
## src/main/java/com/example/demo/engagement/service/impl/ReviewServiceImpl.java

**2. Catalog, reviews & wishlist · modified · +27/−0**

Kiểm tra product visibility, điều phối specification/query repository, hydrate ảnh cho trang và map DTO.

```diff
diff --git a/src/main/java/com/example/demo/engagement/service/impl/ReviewServiceImpl.java b/src/main/java/com/example/demo/engagement/service/impl/ReviewServiceImpl.java
--- a/src/main/java/com/example/demo/engagement/service/impl/ReviewServiceImpl.java
+++ b/src/main/java/com/example/demo/engagement/service/impl/ReviewServiceImpl.java
@@ -59,8 +59,35 @@
         }
         return PageConverter.toResponse(reviews, reviewConverter.toResponseList(reviews.getContent()));
     }
 
+    @org.springframework.beans.factory.annotation.Autowired
+    private com.example.demo.engagement.repository.query.ReviewQueryRepository reviewQueries;
+
+    @Override
+    @Transactional(readOnly = true)
+    public PageResponse<ReviewResponse> getReviewsForProduct(
+            Long productId,
+            Pageable pageable,
+            com.example.demo.engagement.dto.request.ReviewFilter filter) {
+        productService.getProductEntity(productId);
+        filter.validate();
+        reviewQueries.validateVariant(productId, filter.getVariantId());
+        Page<Review> page =
+                reviewRepository.findAll(
+                        com.example.demo.engagement.repository.query.ReviewSpecifications.scoped(
+                                productId, filter),
+                        pageable);
+        if(page.hasContent())reviewRepository.findWithImagesByIdIn(page.stream().map(Review::getId).toList());
+        return PageConverter.toResponse(page,reviewConverter.toResponseList(page.getContent()));
+    }
+    @Override
+    @Transactional(readOnly = true)
+    public com.example.demo.engagement.dto.response.ReviewStatisticsResponse getStatistics(Long productId){
+        productService.getProductEntity(productId);
+        return reviewQueries.statistics(productId);
+    }
+
     @Override
     @Transactional
     public ReviewResponse createReview(
         Long userId,
```
- [src/main/java/com/example/demo/engagement/service/impl/WishlistServiceImpl.java](#file-034) — Owner-scoped paging/ranking, batch load stock, giữ item unavailable và giải thích nguyên nhân.

<a id="file-034"></a>
## src/main/java/com/example/demo/engagement/service/impl/WishlistServiceImpl.java

**2. Catalog, reviews & wishlist · modified · +61/−0**

Owner-scoped paging/ranking, batch load stock, giữ item unavailable và giải thích nguyên nhân.

```diff
diff --git a/src/main/java/com/example/demo/engagement/service/impl/WishlistServiceImpl.java b/src/main/java/com/example/demo/engagement/service/impl/WishlistServiceImpl.java
--- a/src/main/java/com/example/demo/engagement/service/impl/WishlistServiceImpl.java
+++ b/src/main/java/com/example/demo/engagement/service/impl/WishlistServiceImpl.java
@@ -44,8 +44,69 @@
             .toList();
         return PageConverter.toResponse(wishlist, productService.getProductCards(products));
     }
 
+    @org.springframework.beans.factory.annotation.Autowired
+    private com.example.demo.catalog.repository.query.ProductQueryRepository productQueries;
+
+    @org.springframework.beans.factory.annotation.Autowired private com.example.demo.catalog.repository.ProductRepository products;
+    @org.springframework.beans.factory.annotation.Autowired private com.example.demo.catalog.repository.ProductVariantRepository variants;
+
+    @Override
+    @Transactional(readOnly = true)
+    public PageResponse<com.example.demo.engagement.dto.response.WishlistProductResponse>
+            getWishlist(
+                    Long userId,
+                    Pageable pageable,
+                    com.example.demo.catalog.dto.request.ProductFilter filter) {
+        userService.getUserEntity(userId);
+        var page=productQueries.page(filter,pageable,null,userId);
+        var ids=page.stream().map(com.example.demo.catalog.repository.query.ProductQueryRepository.Row::productId).toList();
+        if(ids.isEmpty())return PageConverter.toResponse(page,List.of());
+        var byId =
+                products.findByIdIn(ids).stream()
+                        .collect(
+                                java.util.stream.Collectors.toMap(
+                                        com.example.demo.catalog.entity.Product::getId, p -> p));
+        var ordered=ids.stream().map(byId::get).toList();
+        var cards=productService.getProductCards(ordered);
+        var stock=variants.findByProductIdIn(ids).stream().collect(java.util.stream.Collectors.groupingBy(v->v.getProduct().getId()));
+        var result=new java.util.ArrayList<com.example.demo.engagement.dto.response.WishlistProductResponse>();
+        for(var c:cards){var p=byId.get(c.getId());var reasons=new java.util.ArrayList<String>();
+            if (p.getProductStatus() != com.example.demo.catalog.enums.ProductStatus.ACTIVE)
+                reasons.add("PRODUCT_INACTIVE");
+            if (p.getShop().getShopStatus() != com.example.demo.shop.enums.ShopStatus.ACTIVE)
+                reasons.add("SHOP_INACTIVE");
+            var vs=stock.getOrDefault(p.getId(),List.of());
+            if (vs.stream()
+                    .noneMatch(
+                            v ->
+                                    com.example.demo.catalog.util.ProductVariantUtils
+                                                    .getAvailableStock(v)
+                                            > 0)) reasons.add("OUT_OF_STOCK");
+            if (vs.stream()
+                    .noneMatch(
+                            v ->
+                                    com.example.demo.catalog.util.ProductVariantUtils.isValidPrice(
+                                            v.getSellingPrice()))) reasons.add("NO_VALID_PRICE");
+            boolean purchasable=vs.stream().anyMatch(com.example.demo.catalog.util.ProductVariantUtils::isPurchasable);
+            result.add(
+                    com.example.demo.engagement.dto.response.WishlistProductResponse.builder()
+                            .id(c.getId())
+                            .productName(c.getProductName())
+                            .primaryImageId(c.getPrimaryImageId())
+                            .minPrice(reasons.contains("NO_VALID_PRICE") ? null : c.getMinPrice())
+                            .maxPrice(reasons.contains("NO_VALID_PRICE") ? null : c.getMaxPrice())
+                            .soldCount(c.getSoldCount())
+                            .productStatus(c.getProductStatus())
+                            .rating(c.getRating())
+                            .purchasable(purchasable)
+                            .unavailabilityReasons(reasons)
+                            .build());
+        }
+        return PageConverter.toResponse(page,result);
+    }
+
     @Override
     @Transactional
     public ProductCardResponse addProduct(Long userId, Long productId) {
         // Serialize membership mutations for the same user, including absent rows.
```
- [src/main/java/com/example/demo/shop/controller/ShopController.java](#file-060) — Bind DTO filter, validate raw parameters, chuẩn hóa sort và gọi service. Giữ authorization/ownership hiện có; search/category không nằm trong scope.

<a id="file-060"></a>
## src/main/java/com/example/demo/shop/controller/ShopController.java

**2. Catalog, reviews & wishlist · modified · +29/−6**

Bind DTO filter, validate raw parameters, chuẩn hóa sort và gọi service. Giữ authorization/ownership hiện có; search/category không nằm trong scope.

```diff
diff --git a/src/main/java/com/example/demo/shop/controller/ShopController.java b/src/main/java/com/example/demo/shop/controller/ShopController.java
--- a/src/main/java/com/example/demo/shop/controller/ShopController.java
+++ b/src/main/java/com/example/demo/shop/controller/ShopController.java
@@ -24,9 +24,24 @@
 @RestController
 @RequestMapping("/api/shops")
 public class ShopController {
 
-    private static final Map<String, String> SORT_FIELDS = Map.of("id", "id", "productName", "productName");
+    private static final Map<String, String> SORT_FIELDS =
+            Map.of(
+                    "id",
+                    "id",
+                    "productName",
+                    "productName",
+                    "price",
+                    "price",
+                    "rating",
+                    "rating",
+                    "soldCount",
+                    "soldCount",
+                    "reviewCount",
+                    "reviewCount",
+                    "firstPublishedAt",
+                    "firstPublishedAt");
 
     private final ShopService shopService;
     private final ProductService productService;
 
@@ -46,14 +61,22 @@
     }
 
     @GetMapping("/{shopId}/products")
     public ResponseEntity<PageResponse<ProductCardResponse>> getShopProducts(
-        @PathVariable Long shopId,
-        @PageableDefault(size = 20, sort = "id", direction = Sort.Direction.DESC) Pageable pageable,
-        @RequestParam MultiValueMap<String, String> parameters
-    ) {
+            @PathVariable Long shopId,
+            @jakarta.validation.Valid @org.springframework.web.bind.annotation.ModelAttribute
+                    com.example.demo.catalog.dto.request.ProductFilter filter,
+            @PageableDefault(size = 20, sort = "id", direction = Sort.Direction.DESC)
+                    Pageable pageable,
+            @RequestParam MultiValueMap<String, String> parameters) {
+        com.example.demo.common.validation.FilterParameters.validate(
+                parameters,
+                com.example.demo.common.validation.FilterParameters.allowed(
+                        "minPrice", "maxPrice", "minRating", "inStock"),
+                java.util.Set.of("sort"));
+        filter.validate();
         PageResponse<ProductCardResponse> productResponses = productService.getProductsForShop(
-            shopId, PaginationSupport.prepare(pageable, SORT_FIELDS, parameters)
+            shopId, PaginationSupport.prepare(pageable, SORT_FIELDS, parameters), filter
         );
         return ResponseEntity.ok(productResponses);
     }
 }
```
- [src/main/java/com/example/demo/order/controller/OrderController.java](#file-035) — Bind DTO filter, validate raw parameters, chuẩn hóa sort và gọi service. Giữ authorization/ownership hiện có; search/category không nằm trong scope.

<a id="file-035"></a>
## src/main/java/com/example/demo/order/controller/OrderController.java

**3. Orders & business tabs · modified · +58/−14**

Bind DTO filter, validate raw parameters, chuẩn hóa sort và gọi service. Giữ authorization/ownership hiện có; search/category không nằm trong scope.

```diff
diff --git a/src/main/java/com/example/demo/order/controller/OrderController.java b/src/main/java/com/example/demo/order/controller/OrderController.java
--- a/src/main/java/com/example/demo/order/controller/OrderController.java
+++ b/src/main/java/com/example/demo/order/controller/OrderController.java
@@ -36,11 +36,18 @@
 @RequestMapping("/api/me/orders")
 @PreAuthorize("hasAuthority('ORDER_MANAGE')")
 public class OrderController {
 
-    private static final Map<String, String> SORT_FIELDS = Map.of(
-        "id", "id", "placedAt", "placedAt", "payableTotal", "payableTotal", "orderNumber", "orderNumber"
-    );
+    private static final Map<String, String> SORT_FIELDS =
+            Map.of(
+                    "id",
+                    "id",
+                    "placedAt",
+                    "placedAt",
+                    "payableTotal",
+                    "payableTotal",
+                    "orderNumber",
+                    "orderNumber");
 
     private final OrderService orderService;
 
     private final OrderCommandApplicationService orderCommands;
@@ -51,17 +58,38 @@
     }
 
     @GetMapping
     public ResponseEntity<PageResponse<OrderSummaryResponse>> getOrdersForUser(
-        @AuthenticationPrincipal Jwt jwt,
-        @PageableDefault(size = 20, sort = "placedAt", direction = Sort.Direction.DESC) Pageable pageable,
-        @RequestParam MultiValueMap<String, String> parameters
-    ) {
+            @AuthenticationPrincipal Jwt jwt,
+            @jakarta.validation.Valid @org.springframework.web.bind.annotation.ModelAttribute
+                    com.example.demo.order.dto.request.OrderFilter filter,
+            @PageableDefault(size = 20, sort = "placedAt", direction = Sort.Direction.DESC)
+                    Pageable pageable,
+            @RequestParam MultiValueMap<String, String> parameters) {
         Long userId = JwtUtils.getUserId(jwt);
+        com.example.demo.common.validation.FilterParameters.validate(
+                parameters,
+                com.example.demo.common.validation.FilterParameters.allowed(
+                        "status", "tab", "placedFrom", "placedTo", "shopId", "paymentStatus"),
+                java.util.Set.of("sort", "status"));
+        filter.validate();
         PageResponse<OrderSummaryResponse> orderResponses = orderService.getOrdersForUser(
-            userId, PaginationSupport.prepare(pageable, SORT_FIELDS, parameters)
+            userId, PaginationSupport.prepare(pageable, SORT_FIELDS, parameters), filter
         );
         return ResponseEntity.ok(orderResponses);
+    }
+
+    @GetMapping("/tab-counts")
+    public ResponseEntity<java.util.Map<com.example.demo.order.enums.OrderTab, Long>> tabCounts(
+            @AuthenticationPrincipal Jwt jwt,
+            @jakarta.validation.Valid @org.springframework.web.bind.annotation.ModelAttribute
+                    com.example.demo.order.dto.request.OrderFilter filter,
+            @RequestParam MultiValueMap<String, String> parameters) {
+        com.example.demo.common.validation.FilterParameters.validate(
+                parameters,
+                java.util.Set.of("placedFrom", "placedTo", "shopId", "paymentStatus"),
+                java.util.Set.of());
+        return ResponseEntity.ok(orderService.getTabCounts(JwtUtils.getUserId(jwt),filter));
     }
 
     @GetMapping("/{orderId}")
     public ResponseEntity<OrderResponse> getOrder(
@@ -78,16 +106,32 @@
         orderService.confirmReceipt(JwtUtils.getUserId(jwt), orderId);
         return ResponseEntity.noContent().build();
     }
 
-    @Operation(parameters = @Parameter(name = "Idempotency-Key", in = ParameterIn.HEADER,
-        required = true, description = "Reuse the same key for the same logical command; success-only replay",
-        schema = @Schema(type = "string", minLength = 1, maxLength = 128, pattern = "[A-Za-z0-9._:-]{1,128}")))
-    @ApiResponse(responseCode = "200", description = "Original committed empty success", content = @Content)
+    @Operation(
+            parameters =
+                    @Parameter(
+                            name = "Idempotency-Key",
+                            in = ParameterIn.HEADER,
+                            required = true,
+                            description =
+                                    "Reuse the same key for the same logical command; success-only"
+                                        + " replay",
+                            schema =
+                                    @Schema(
+                                            type = "string",
+                                            minLength = 1,
+                                            maxLength = 128,
+                                            pattern = "[A-Za-z0-9._:-]{1,128}")))
+    @ApiResponse(
+            responseCode = "200",
+            description = "Original committed empty success",
+            content = @Content)
     @PostMapping("/{orderId}/pay")
     @PreAuthorize("hasAuthority('ORDER_MANAGE') and hasAuthority('PAYMENT_MANAGE')")
     public ResponseEntity<byte[]> payForOrder(
-        @AuthenticationPrincipal Jwt jwt, @PathVariable Long orderId, @RequestHeader HttpHeaders headers
-    ) {
+            @AuthenticationPrincipal Jwt jwt,
+            @PathVariable Long orderId,
+            @RequestHeader HttpHeaders headers) {
         return orderCommands.pay(JwtUtils.getUserId(jwt), orderId, headers);
     }
 }
```
- [src/main/java/com/example/demo/order/dto/request/OrderFilter.java](#file-036) — DTO statuses/tab, ngày đặt, shop và payment status; tab/status loại trừ nhau.

<a id="file-036"></a>
## src/main/java/com/example/demo/order/dto/request/OrderFilter.java

**3. Orders & business tabs · new · +35/−0**

DTO statuses/tab, ngày đặt, shop và payment status; tab/status loại trừ nhau.

```diff
diff --git a/src/main/java/com/example/demo/order/dto/request/OrderFilter.java b/src/main/java/com/example/demo/order/dto/request/OrderFilter.java
new file mode 100644
--- /dev/null
+++ b/src/main/java/com/example/demo/order/dto/request/OrderFilter.java
@@ -0,0 +1,35 @@
+package com.example.demo.order.dto.request;
+
+import com.example.demo.common.validation.FilterParameters;
+import com.example.demo.order.enums.*;
+import com.example.demo.payment.enums.PaymentStatus;
+
+import jakarta.validation.constraints.Positive;
+
+import lombok.Data;
+
+import java.time.LocalDate;
+import java.util.*;
+
+@Data
+public class OrderFilter {
+    private Set<OrderStatus> status = new LinkedHashSet<>();
+    private OrderTab tab;
+
+    @org.springframework.format.annotation.DateTimeFormat(
+            iso = org.springframework.format.annotation.DateTimeFormat.ISO.DATE)
+    private LocalDate placedFrom;
+
+    @org.springframework.format.annotation.DateTimeFormat(
+            iso = org.springframework.format.annotation.DateTimeFormat.ISO.DATE)
+    private LocalDate placedTo;
+
+    @Positive private Long shopId;
+    private PaymentStatus paymentStatus;
+
+    public void validate() {
+        FilterParameters.dates(placedFrom, placedTo);
+        if (tab != null && !status.isEmpty())
+            FilterParameters.fail("tab and status are mutually exclusive");
+    }
+}
```
- [src/main/java/com/example/demo/order/enums/OrderTab.java](#file-037) — Các wire value ALL, AWAITING_PAYMENT, AWAITING_SHIPMENT, IN_TRANSIT, AWAITING_RECEIPT_CONFIRMATION, COMPLETED.

<a id="file-037"></a>
## src/main/java/com/example/demo/order/enums/OrderTab.java

**3. Orders & business tabs · new · +10/−0**

Các wire value ALL, AWAITING_PAYMENT, AWAITING_SHIPMENT, IN_TRANSIT, AWAITING_RECEIPT_CONFIRMATION, COMPLETED.

```diff
diff --git a/src/main/java/com/example/demo/order/enums/OrderTab.java b/src/main/java/com/example/demo/order/enums/OrderTab.java
new file mode 100644
--- /dev/null
+++ b/src/main/java/com/example/demo/order/enums/OrderTab.java
@@ -0,0 +1,10 @@
+package com.example.demo.order.enums;
+
+public enum OrderTab {
+    ALL,
+    AWAITING_PAYMENT,
+    AWAITING_SHIPMENT,
+    IN_TRANSIT,
+    AWAITING_RECEIPT_CONFIRMATION,
+    COMPLETED
+}
```
- [src/main/java/com/example/demo/order/repository/OrderRepository.java](#file-038) — Specifications và fetch graph to-one; root paging tách collection hydration.

<a id="file-038"></a>
## src/main/java/com/example/demo/order/repository/OrderRepository.java

**3. Orders & business tabs · modified · +5/−1**

Specifications và fetch graph to-one; root paging tách collection hydration.

```diff
diff --git a/src/main/java/com/example/demo/order/repository/OrderRepository.java b/src/main/java/com/example/demo/order/repository/OrderRepository.java
--- a/src/main/java/com/example/demo/order/repository/OrderRepository.java
+++ b/src/main/java/com/example/demo/order/repository/OrderRepository.java
@@ -9,9 +9,13 @@
 import org.springframework.data.jpa.repository.EntityGraph;
 import org.springframework.data.jpa.repository.JpaRepository;
 import org.springframework.data.jpa.repository.Lock;
 
-public interface OrderRepository extends JpaRepository<Order, Long> {
+public interface OrderRepository extends JpaRepository<Order, Long>, org.springframework.data.jpa.repository.JpaSpecificationExecutor<Order> {
+    @Override
+    @EntityGraph(attributePaths={"checkout","shop"})
+    Page<Order> findAll(org.springframework.data.jpa.domain.Specification<Order> spec, Pageable pageable);
+
     @Lock(LockModeType.PESSIMISTIC_WRITE)
     Optional<Order> findForUpdateByCheckoutUserIdAndId(Long userId, Long orderId);
 
     @EntityGraph(
```
- [src/main/java/com/example/demo/order/repository/query/OrderSpecifications.java](#file-039) — Bắt buộc ownership; latest payment theo ID; phân biệt COD/MOMO; predicates tab dùng chung cho list và counts.

<a id="file-039"></a>
## src/main/java/com/example/demo/order/repository/query/OrderSpecifications.java

**3. Orders & business tabs · new · +74/−0**

Bắt buộc ownership; latest payment theo ID; phân biệt COD/MOMO; predicates tab dùng chung cho list và counts.

```diff
diff --git a/src/main/java/com/example/demo/order/repository/query/OrderSpecifications.java b/src/main/java/com/example/demo/order/repository/query/OrderSpecifications.java
new file mode 100644
--- /dev/null
+++ b/src/main/java/com/example/demo/order/repository/query/OrderSpecifications.java
@@ -0,0 +1,74 @@
+package com.example.demo.order.repository.query;
+
+import com.example.demo.common.validation.FilterParameters;
+import com.example.demo.order.dto.request.OrderFilter;
+import com.example.demo.order.entity.Order;
+import com.example.demo.order.enums.*;
+import com.example.demo.payment.entity.Payment;
+
+import jakarta.persistence.criteria.*;
+
+import org.springframework.data.jpa.domain.Specification;
+
+import java.util.*;
+
+public final class OrderSpecifications {
+    private OrderSpecifications() {}
+
+    public static Specification<Order> scoped(Long userId, OrderFilter f, OrderTab countTab) {
+        return (r, q, b) -> {
+            var p = new ArrayList<Predicate>();
+            p.add(b.equal(r.get("checkout").get("user").get("id"), userId));
+            if (f.getShopId() != null) p.add(b.equal(r.get("shop").get("id"), f.getShopId()));
+            if (f.getPlacedFrom() != null)
+                p.add(
+                        b.greaterThanOrEqualTo(
+                                r.get("placedAt"), FilterParameters.start(f.getPlacedFrom())));
+            if (f.getPlacedTo() != null)
+                p.add(b.lessThan(r.get("placedAt"), FilterParameters.end(f.getPlacedTo())));
+            var latest = q.subquery(Long.class);
+            var px = latest.from(Payment.class);
+            latest.select(b.max(px.get("id"))).where(b.equal(px.get("order"), r));
+            var waiting = q.subquery(Long.class);
+            var pay = waiting.from(Payment.class);
+            waiting.select(pay.get("id"))
+                    .where(
+                            b.equal(pay.get("id"), latest),
+                            b.equal(pay.get("paymentMethod").as(String.class), "MOMO"),
+                            pay.get("paymentStatus").as(String.class).in("PENDING", "FAILED"));
+            Predicate await =
+                    b.and(
+                            b.equal(r.get("orderStatus").as(String.class), "PENDING"),
+                            b.exists(waiting));
+            if (f.getPaymentStatus() != null) {
+                var s = q.subquery(Long.class);
+                var x = s.from(Payment.class);
+                s.select(x.get("id"))
+                        .where(
+                                b.equal(x.get("id"), latest),
+                                b.equal(x.get("paymentStatus"), f.getPaymentStatus()));
+                p.add(b.exists(s));
+            }
+            OrderTab tab = countTab == null ? f.getTab() : countTab;
+            if (countTab == null && !f.getStatus().isEmpty())
+                p.add(r.get("orderStatus").in(f.getStatus()));
+            if (tab != null)
+                switch (tab) {
+                    case AWAITING_PAYMENT -> p.add(await);
+                    case AWAITING_SHIPMENT ->
+                            p.add(
+                                    b.and(
+                                            r.get("orderStatus")
+                                                    .as(String.class)
+                                                    .in("PENDING", "CONFIRMED", "PROCESSING"),
+                                            b.not(await)));
+                    case IN_TRANSIT -> p.add(b.equal(r.get("orderStatus"), OrderStatus.SHIPPED));
+                    case AWAITING_RECEIPT_CONFIRMATION ->
+                            p.add(b.equal(r.get("orderStatus"), OrderStatus.DELIVERED));
+                    case COMPLETED -> p.add(b.equal(r.get("orderStatus"), OrderStatus.COMPLETED));
+                    default -> {}
+                }
+            return b.and(p.toArray(Predicate[]::new));
+        };
+    }
+}
```
- [src/main/java/com/example/demo/order/service/OrderService.java](#file-040) — Thêm list filter và map tab counts.

<a id="file-040"></a>
## src/main/java/com/example/demo/order/service/OrderService.java

**3. Orders & business tabs · modified · +3/−0**

Thêm list filter và map tab counts.

```diff
diff --git a/src/main/java/com/example/demo/order/service/OrderService.java b/src/main/java/com/example/demo/order/service/OrderService.java
--- a/src/main/java/com/example/demo/order/service/OrderService.java
+++ b/src/main/java/com/example/demo/order/service/OrderService.java
@@ -13,8 +13,11 @@
 import org.springframework.data.domain.Pageable;
 
 public interface OrderService {
     PageResponse<OrderSummaryResponse> getOrdersForUser(Long userId, Pageable pageable);
+
+    PageResponse<OrderSummaryResponse> getOrdersForUser(Long userId, Pageable pageable, com.example.demo.order.dto.request.OrderFilter filter);
+    java.util.Map<com.example.demo.order.enums.OrderTab,Long> getTabCounts(Long userId, com.example.demo.order.dto.request.OrderFilter filter);
 
     OrderResponse getOrder(Long userId, Long orderId);
 
     Order getOrderEntity(Long userId, Long orderId);
```
- [src/main/java/com/example/demo/order/service/impl/OrderServiceImpl.java](#file-041) — Điều phối owner-scoped order query, batch items và counts theo các business tab.

<a id="file-041"></a>
## src/main/java/com/example/demo/order/service/impl/OrderServiceImpl.java

**3. Orders & business tabs · modified · +28/−0**

Điều phối owner-scoped order query, batch items và counts theo các business tab.

```diff
diff --git a/src/main/java/com/example/demo/order/service/impl/OrderServiceImpl.java b/src/main/java/com/example/demo/order/service/impl/OrderServiceImpl.java
--- a/src/main/java/com/example/demo/order/service/impl/OrderServiceImpl.java
+++ b/src/main/java/com/example/demo/order/service/impl/OrderServiceImpl.java
@@ -92,8 +92,36 @@
     }
 
     @Override
     @Transactional(readOnly = true)
+    public PageResponse<OrderSummaryResponse> getOrdersForUser(
+            Long userId, Pageable pageable, com.example.demo.order.dto.request.OrderFilter filter) {
+        filter.validate();
+        Page<Order> orders =
+                orderRepository.findAll(
+                        com.example.demo.order.repository.query.OrderSpecifications.scoped(
+                                userId, filter, null),
+                        pageable);
+        if(orders.hasContent())orderRepository.findWithOrderItemsByIdIn(orders.stream().map(Order::getId).toList());
+        return PageConverter.toResponse(orders,orderConverter.toSummaryResponseList(orders.getContent()));
+    }
+
+    @Override
+    @Transactional(readOnly = true)
+    public java.util.Map<com.example.demo.order.enums.OrderTab, Long> getTabCounts(
+            Long userId, com.example.demo.order.dto.request.OrderFilter filter) {
+        filter.validate();var counts=new java.util.LinkedHashMap<com.example.demo.order.enums.OrderTab,Long>();
+        for (var tab : com.example.demo.order.enums.OrderTab.values())
+            counts.put(
+                    tab,
+                    orderRepository.count(
+                            com.example.demo.order.repository.query.OrderSpecifications.scoped(
+                                    userId, filter, tab)));
+        return counts;
+    }
+
+    @Override
+    @Transactional(readOnly = true)
     public OrderResponse getOrder(Long userId, Long orderId) {
         Order order = getOrderEntity(userId, orderId);
         return orderConverter.toResponse(
             order,
```
- [src/main/java/com/example/demo/promotion/controller/ShopVoucherController.java](#file-042) — Bind DTO filter, validate raw parameters, chuẩn hóa sort và gọi service. Giữ authorization/ownership hiện có; search/category không nằm trong scope.

<a id="file-042"></a>
## src/main/java/com/example/demo/promotion/controller/ShopVoucherController.java

**4. Vouchers & checkout evaluation · modified · +27/−8**

Bind DTO filter, validate raw parameters, chuẩn hóa sort và gọi service. Giữ authorization/ownership hiện có; search/category không nằm trong scope.

```diff
diff --git a/src/main/java/com/example/demo/promotion/controller/ShopVoucherController.java b/src/main/java/com/example/demo/promotion/controller/ShopVoucherController.java
--- a/src/main/java/com/example/demo/promotion/controller/ShopVoucherController.java
+++ b/src/main/java/com/example/demo/promotion/controller/ShopVoucherController.java
@@ -22,9 +22,9 @@
 public class ShopVoucherController {
 
     private static final Map<String, String> SORT_FIELDS = Map.of(
         "id", "id", "title", "title", "validFrom", "validFrom", "validUntil", "validUntil",
-        "discountValue", "discountValue"
+        "discountValue", "discountValue", "savings", "savings"
     );
 
     private final ShopVoucherService shopVoucherService;
 
@@ -33,15 +33,34 @@
     }
 
     @GetMapping
     public ResponseEntity<PageResponse<ShopVoucherSummaryResponse>> getShopVouchers(
-        @PathVariable Long shopId,
-        @PageableDefault(size = 20, sort = "id", direction = Sort.Direction.DESC) Pageable pageable,
-        @RequestParam MultiValueMap<String, String> parameters
-    ) {
-        PageResponse<ShopVoucherSummaryResponse> shopVoucherResponses = shopVoucherService.getShopVouchers(
-            shopId, PaginationSupport.prepare(pageable, SORT_FIELDS, parameters)
-        );
+            @PathVariable Long shopId,
+            @jakarta.validation.Valid @org.springframework.web.bind.annotation.ModelAttribute
+                    com.example.demo.promotion.dto.request.VoucherFilter filter,
+            @org.springframework.security.core.annotation.AuthenticationPrincipal
+                    org.springframework.security.oauth2.jwt.Jwt jwt,
+            @PageableDefault(size = 20, sort = "id", direction = Sort.Direction.DESC)
+                    Pageable pageable,
+            @RequestParam MultiValueMap<String, String> parameters) {
+        com.example.demo.common.validation.FilterParameters.validate(
+                parameters,
+                com.example.demo.common.validation.FilterParameters.allowed(
+                        "availability", "discountType", "applicableToCart"),
+                java.util.Set.of("sort"));
+        filter.validate();
+        boolean savings =
+                parameters.getOrDefault("sort", java.util.List.of()).stream()
+                        .anyMatch(x -> x.equals("savings") || x.startsWith("savings,"));
+        if (savings && parameters.get("sort").size() != 1)
+            throw new com.example.demo.common.exception.BusinessValidationException(
+                    "Savings requires a single requested sort");
+        PageResponse<ShopVoucherSummaryResponse> shopVoucherResponses =
+                shopVoucherService.getFilteredVouchers(
+                        jwt == null ? null : com.example.demo.auth.util.JwtUtils.getUserId(jwt),
+                        shopId,
+                        PaginationSupport.prepare(pageable, SORT_FIELDS, parameters),
+                        filter);
         return ResponseEntity.ok(shopVoucherResponses);
     }
 
     @GetMapping("/{voucherId}")
```
- [src/main/java/com/example/demo/promotion/controller/UserPlatformVoucherController.java](#file-043) — Bind DTO filter, validate raw parameters, chuẩn hóa sort và gọi service. Giữ authorization/ownership hiện có; search/category không nằm trong scope.

<a id="file-043"></a>
## src/main/java/com/example/demo/promotion/controller/UserPlatformVoucherController.java

**4. Vouchers & checkout evaluation · modified · +37/−11**

Bind DTO filter, validate raw parameters, chuẩn hóa sort và gọi service. Giữ authorization/ownership hiện có; search/category không nằm trong scope.

```diff
diff --git a/src/main/java/com/example/demo/promotion/controller/UserPlatformVoucherController.java b/src/main/java/com/example/demo/promotion/controller/UserPlatformVoucherController.java
--- a/src/main/java/com/example/demo/promotion/controller/UserPlatformVoucherController.java
+++ b/src/main/java/com/example/demo/promotion/controller/UserPlatformVoucherController.java
@@ -2,9 +2,8 @@
 
 import com.example.demo.auth.util.JwtUtils;
 import com.example.demo.common.pagination.PaginationSupport;
 import com.example.demo.common.response.PageResponse;
-import com.example.demo.promotion.dto.response.PlatformVoucherDetailResponse;
 import com.example.demo.promotion.dto.response.PlatformVoucherSummaryResponse;
 import com.example.demo.promotion.service.UserPlatformVoucherService;
 import java.util.Map;
 import org.springframework.data.domain.Pageable;
@@ -16,21 +15,30 @@
 import org.springframework.security.access.prepost.PreAuthorize;
 import org.springframework.security.core.annotation.AuthenticationPrincipal;
 import org.springframework.security.oauth2.jwt.Jwt;
 import org.springframework.web.bind.annotation.GetMapping;
-import org.springframework.web.bind.annotation.PathVariable;
 import org.springframework.web.bind.annotation.RequestMapping;
 import org.springframework.web.bind.annotation.RestController;
 
 @RestController
 @RequestMapping("/api/me/platform-vouchers")
 @PreAuthorize("hasAuthority('PLATFORM_VOUCHER_READ')")
 public class UserPlatformVoucherController {
 
-    private static final Map<String, String> SORT_FIELDS = Map.of(
-        "id", "platformVoucher.id", "title", "platformVoucher.title", "validUntil", "platformVoucher.validUntil",
-        "validFrom", "platformVoucher.validFrom", "quantity", "quantity"
-    );
+    private static final Map<String, String> SORT_FIELDS =
+            Map.of(
+                    "id",
+                    "platformVoucher.id",
+                    "title",
+                    "platformVoucher.title",
+                    "validUntil",
+                    "platformVoucher.validUntil",
+                    "validFrom",
+                    "platformVoucher.validFrom",
+                    "quantity",
+                    "quantity",
+                    "savings",
+                    "savings");
 
     private final UserPlatformVoucherService userPlatformVoucherService;
 
     public UserPlatformVoucherController(UserPlatformVoucherService userPlatformVoucherService) {
@@ -38,14 +46,32 @@
     }
 
     @GetMapping
     public ResponseEntity<PageResponse<PlatformVoucherSummaryResponse>> getPlatformVouchers(
-        @AuthenticationPrincipal Jwt jwt,
-        @PageableDefault(size = 20, sort = "id", direction = Sort.Direction.DESC) Pageable pageable,
-        @RequestParam MultiValueMap<String, String> parameters
-    ) {
+            @AuthenticationPrincipal Jwt jwt,
+            @jakarta.validation.Valid @org.springframework.web.bind.annotation.ModelAttribute
+                    com.example.demo.promotion.dto.request.VoucherFilter filter,
+            @PageableDefault(size = 20, sort = "id", direction = Sort.Direction.DESC)
+                    Pageable pageable,
+            @RequestParam MultiValueMap<String, String> parameters) {
         Long userId = JwtUtils.getUserId(jwt);
+        com.example.demo.common.validation.FilterParameters.validate(
+                parameters,
+                com.example.demo.common.validation.FilterParameters.allowed(
+                        "availability", "discountType", "applicableToCart"),
+                java.util.Set.of("sort"));
+        filter.validate();
+        boolean savings =
+                parameters.getOrDefault("sort", java.util.List.of()).stream()
+                        .anyMatch(x -> x.equals("savings") || x.startsWith("savings,"));
+        if (savings && parameters.get("sort").size() != 1)
+            throw new com.example.demo.common.exception.BusinessValidationException(
+                    "Savings requires a single requested sort");
         PageResponse<PlatformVoucherSummaryResponse> responses =
-            userPlatformVoucherService.getPlatformVouchers(userId, PaginationSupport.prepare(pageable, SORT_FIELDS, parameters));
+                userPlatformVoucherService.getFilteredVouchers(
+                        userId,
+                        null,
+                        PaginationSupport.prepare(pageable, SORT_FIELDS, parameters),
+                        filter);
         return ResponseEntity.ok(responses);
     }
 }
```
- [src/main/java/com/example/demo/promotion/controller/VoucherController.java](#file-044) — Bind DTO filter, validate raw parameters, chuẩn hóa sort và gọi service. Giữ authorization/ownership hiện có; search/category không nằm trong scope.

<a id="file-044"></a>
## src/main/java/com/example/demo/promotion/controller/VoucherController.java

**4. Vouchers & checkout evaluation · modified · +25/−5**

Bind DTO filter, validate raw parameters, chuẩn hóa sort và gọi service. Giữ authorization/ownership hiện có; search/category không nằm trong scope.

```diff
diff --git a/src/main/java/com/example/demo/promotion/controller/VoucherController.java b/src/main/java/com/example/demo/promotion/controller/VoucherController.java
--- a/src/main/java/com/example/demo/promotion/controller/VoucherController.java
+++ b/src/main/java/com/example/demo/promotion/controller/VoucherController.java
@@ -22,9 +22,9 @@
 public class VoucherController {
 
     private static final Map<String, String> SORT_FIELDS = Map.of(
         "id", "id", "title", "title", "validFrom", "validFrom", "validUntil", "validUntil",
-        "discountValue", "discountValue"
+        "discountValue", "discountValue", "savings", "savings"
     );
 
     private final PlatformVoucherService platformVoucherService;
 
@@ -33,13 +33,33 @@
     }
 
     @GetMapping
     public ResponseEntity<PageResponse<PlatformVoucherSummaryResponse>> getPlatformVouchers(
-        @PageableDefault(size = 20, sort = "id", direction = Sort.Direction.DESC) Pageable pageable,
-        @RequestParam MultiValueMap<String, String> parameters
-    ) {
+            @jakarta.validation.Valid @org.springframework.web.bind.annotation.ModelAttribute
+                    com.example.demo.promotion.dto.request.VoucherFilter filter,
+            @org.springframework.security.core.annotation.AuthenticationPrincipal
+                    org.springframework.security.oauth2.jwt.Jwt jwt,
+            @PageableDefault(size = 20, sort = "id", direction = Sort.Direction.DESC)
+                    Pageable pageable,
+            @RequestParam MultiValueMap<String, String> parameters) {
+        com.example.demo.common.validation.FilterParameters.validate(
+                parameters,
+                com.example.demo.common.validation.FilterParameters.allowed(
+                        "availability", "discountType", "applicableToCart"),
+                java.util.Set.of("sort"));
+        filter.validate();
+        boolean savings =
+                parameters.getOrDefault("sort", java.util.List.of()).stream()
+                        .anyMatch(x -> x.equals("savings") || x.startsWith("savings,"));
+        if (savings && parameters.get("sort").size() != 1)
+            throw new com.example.demo.common.exception.BusinessValidationException(
+                    "Savings requires a single requested sort");
         PageResponse<PlatformVoucherSummaryResponse> platformVoucherResponses =
-            platformVoucherService.getPlatformVouchers(PaginationSupport.prepare(pageable, SORT_FIELDS, parameters));
+                platformVoucherService.getFilteredVouchers(
+                        jwt == null ? null : com.example.demo.auth.util.JwtUtils.getUserId(jwt),
+                        null,
+                        PaginationSupport.prepare(pageable, SORT_FIELDS, parameters),
+                        filter);
         return ResponseEntity.ok(platformVoucherResponses);
     }
 
     @GetMapping("/{voucherId}")
```
- [src/main/java/com/example/demo/promotion/dto/request/VoucherFilter.java](#file-045) — availability active/upcoming, discountType và applicableToCart; không thêm search.

<a id="file-045"></a>
## src/main/java/com/example/demo/promotion/dto/request/VoucherFilter.java

**4. Vouchers & checkout evaluation · new · +20/−0**

availability active/upcoming, discountType và applicableToCart; không thêm search.

```diff
diff --git a/src/main/java/com/example/demo/promotion/dto/request/VoucherFilter.java b/src/main/java/com/example/demo/promotion/dto/request/VoucherFilter.java
new file mode 100644
--- /dev/null
+++ b/src/main/java/com/example/demo/promotion/dto/request/VoucherFilter.java
@@ -0,0 +1,20 @@
+package com.example.demo.promotion.dto.request;
+
+import com.example.demo.common.validation.FilterParameters;
+import com.example.demo.promotion.enums.DiscountType;
+
+import lombok.Data;
+
+@Data
+public class VoucherFilter {
+    private String availability;
+    private DiscountType discountType;
+    private Boolean applicableToCart;
+
+    public void validate() {
+        if (availability != null
+                && !availability.equals("active")
+                && !availability.equals("upcoming"))
+            FilterParameters.fail("availability must be active or upcoming");
+    }
+}
```
- [src/main/java/com/example/demo/promotion/dto/response/CartEvaluationResponse.java](#file-046) — Response contextual: applicable, signed savings, currency VND.

<a id="file-046"></a>
## src/main/java/com/example/demo/promotion/dto/response/CartEvaluationResponse.java

**4. Vouchers & checkout evaluation · new · +5/−0**

Response contextual: applicable, signed savings, currency VND.

```diff
diff --git a/src/main/java/com/example/demo/promotion/dto/response/CartEvaluationResponse.java b/src/main/java/com/example/demo/promotion/dto/response/CartEvaluationResponse.java
new file mode 100644
--- /dev/null
+++ b/src/main/java/com/example/demo/promotion/dto/response/CartEvaluationResponse.java
@@ -0,0 +1,5 @@
+package com.example.demo.promotion.dto.response;
+
+import java.math.BigDecimal;
+
+public record CartEvaluationResponse(boolean applicable, BigDecimal savings, String currency) {}
```
- [src/main/java/com/example/demo/promotion/dto/response/PlatformVoucherSummaryResponse.java](#file-047) — Thêm cartEvaluation tùy chọn; ordinary voucher response không xuất trường này.

<a id="file-047"></a>
## src/main/java/com/example/demo/promotion/dto/response/PlatformVoucherSummaryResponse.java

**4. Vouchers & checkout evaluation · modified · +2/−0**

Thêm cartEvaluation tùy chọn; ordinary voucher response không xuất trường này.

```diff
diff --git a/src/main/java/com/example/demo/promotion/dto/response/PlatformVoucherSummaryResponse.java b/src/main/java/com/example/demo/promotion/dto/response/PlatformVoucherSummaryResponse.java
--- a/src/main/java/com/example/demo/promotion/dto/response/PlatformVoucherSummaryResponse.java
+++ b/src/main/java/com/example/demo/promotion/dto/response/PlatformVoucherSummaryResponse.java
@@ -14,8 +14,10 @@
 @NoArgsConstructor
 @AllArgsConstructor(access = AccessLevel.PRIVATE)
 public class PlatformVoucherSummaryResponse {
 
+    @com.fasterxml.jackson.annotation.JsonInclude(com.fasterxml.jackson.annotation.JsonInclude.Include.NON_NULL)
+    private CartEvaluationResponse cartEvaluation;
     private Long id;
     private String title;
     private Instant validFrom;
     private Instant validUntil;
```
- [src/main/java/com/example/demo/promotion/dto/response/ShopVoucherSummaryResponse.java](#file-048) — Thêm cartEvaluation tùy chọn; ordinary voucher response không xuất trường này.

<a id="file-048"></a>
## src/main/java/com/example/demo/promotion/dto/response/ShopVoucherSummaryResponse.java

**4. Vouchers & checkout evaluation · modified · +2/−0**

Thêm cartEvaluation tùy chọn; ordinary voucher response không xuất trường này.

```diff
diff --git a/src/main/java/com/example/demo/promotion/dto/response/ShopVoucherSummaryResponse.java b/src/main/java/com/example/demo/promotion/dto/response/ShopVoucherSummaryResponse.java
--- a/src/main/java/com/example/demo/promotion/dto/response/ShopVoucherSummaryResponse.java
+++ b/src/main/java/com/example/demo/promotion/dto/response/ShopVoucherSummaryResponse.java
@@ -14,8 +14,10 @@
 @NoArgsConstructor
 @AllArgsConstructor(access = AccessLevel.PRIVATE)
 public class ShopVoucherSummaryResponse {
 
+    @com.fasterxml.jackson.annotation.JsonInclude(com.fasterxml.jackson.annotation.JsonInclude.Include.NON_NULL)
+    private CartEvaluationResponse cartEvaluation;
     private Long id;
     private String title;
     private Instant validFrom;
     private Instant validUntil;
```
- [src/main/java/com/example/demo/promotion/repository/PlatformVoucherRepository.java](#file-049) — Batch query/eligibility phục vụ voucher lists, allocation và expiry end-exclusive.

<a id="file-049"></a>
## src/main/java/com/example/demo/promotion/repository/PlatformVoucherRepository.java

**4. Vouchers & checkout evaluation · modified · +1/−1**

Batch query/eligibility phục vụ voucher lists, allocation và expiry end-exclusive.

```diff
diff --git a/src/main/java/com/example/demo/promotion/repository/PlatformVoucherRepository.java b/src/main/java/com/example/demo/promotion/repository/PlatformVoucherRepository.java
--- a/src/main/java/com/example/demo/promotion/repository/PlatformVoucherRepository.java
+++ b/src/main/java/com/example/demo/promotion/repository/PlatformVoucherRepository.java
@@ -15,9 +15,9 @@
 public interface PlatformVoucherRepository extends JpaRepository<PlatformVoucher, Long> {
     @Lock(LockModeType.PESSIMISTIC_WRITE)
     Optional<PlatformVoucher> findForUpdateById(Long voucherId);
 
-    Page<PlatformVoucher> findByValidUntilIsNullOrValidUntilGreaterThanEqual(
+    Page<PlatformVoucher> findByValidUntilIsNullOrValidUntilGreaterThan(
         Instant validUntil, Pageable pageable
     );
 
     @Query(
```
- [src/main/java/com/example/demo/promotion/repository/ShopVoucherRepository.java](#file-050) — Batch query/eligibility phục vụ voucher lists, allocation và expiry end-exclusive.

<a id="file-050"></a>
## src/main/java/com/example/demo/promotion/repository/ShopVoucherRepository.java

**4. Vouchers & checkout evaluation · modified · +1/−1**

Batch query/eligibility phục vụ voucher lists, allocation và expiry end-exclusive.

```diff
diff --git a/src/main/java/com/example/demo/promotion/repository/ShopVoucherRepository.java b/src/main/java/com/example/demo/promotion/repository/ShopVoucherRepository.java
--- a/src/main/java/com/example/demo/promotion/repository/ShopVoucherRepository.java
+++ b/src/main/java/com/example/demo/promotion/repository/ShopVoucherRepository.java
@@ -17,9 +17,9 @@
     @Lock(LockModeType.PESSIMISTIC_WRITE)
     Optional<ShopVoucher> findForUpdateByIdAndShopId(Long voucherId, Long shopId);
 
     @Query("SELECT v FROM ShopVoucher v WHERE v.shop.id = :shopId AND v.shop.shopStatus = :status " +
-        "AND (v.validUntil IS NULL OR v.validUntil >= :now) " +
+        "AND (v.validUntil IS NULL OR v.validUntil > :now) " +
         "AND (v.usageLimit IS NULL OR v.usageLimit > 0)")
     Page<ShopVoucher> findRetrievableByShopId(
         @Param("shopId") Long shopId, @Param("status") ShopStatus status,
         @Param("now") Instant now, Pageable pageable
```
- [src/main/java/com/example/demo/promotion/repository/UserPlatformVoucherRepository.java](#file-051) — Batch query/eligibility phục vụ voucher lists, allocation và expiry end-exclusive.

<a id="file-051"></a>
## src/main/java/com/example/demo/promotion/repository/UserPlatformVoucherRepository.java

**4. Vouchers & checkout evaluation · modified · +4/−1**

Batch query/eligibility phục vụ voucher lists, allocation và expiry end-exclusive.

```diff
diff --git a/src/main/java/com/example/demo/promotion/repository/UserPlatformVoucherRepository.java b/src/main/java/com/example/demo/promotion/repository/UserPlatformVoucherRepository.java
--- a/src/main/java/com/example/demo/promotion/repository/UserPlatformVoucherRepository.java
+++ b/src/main/java/com/example/demo/promotion/repository/UserPlatformVoucherRepository.java
@@ -12,17 +12,20 @@
 import org.springframework.data.jpa.repository.Query;
 import org.springframework.data.repository.query.Param;
 
 public interface UserPlatformVoucherRepository extends JpaRepository<UserPlatformVoucher, Long> {
+    @EntityGraph(attributePaths="platformVoucher")
+    java.util.List<UserPlatformVoucher> findByUserIdAndPlatformVoucherIdIn(Long userId, java.util.List<Long> ids);
+
     @Lock(LockModeType.PESSIMISTIC_WRITE)
     Optional<UserPlatformVoucher> findForUpdateByUserIdAndPlatformVoucherId(
         Long userId,
         Long platformVoucherId
     );
 
     @EntityGraph(attributePaths = "platformVoucher")
     @Query("SELECT a FROM UserPlatformVoucher a WHERE a.user.id = :userId AND a.quantity > 0 " +
-        "AND (a.platformVoucher.validUntil IS NULL OR a.platformVoucher.validUntil >= :now)")
+        "AND (a.platformVoucher.validUntil IS NULL OR a.platformVoucher.validUntil > :now)")
     Page<UserPlatformVoucher> findRetrievableByUserId(
         @Param("userId") Long userId, @Param("now") Instant now, Pageable pageable
     );
```
- [src/main/java/com/example/demo/promotion/repository/query/VoucherQueryRepository.java](#file-052) — Baseline empty-slot và candidate evaluation trong PostgreSQL trước LIMIT/OFFSET/count; sort aliases cố định; xử lý retained-voucher errors.

<a id="file-052"></a>
## src/main/java/com/example/demo/promotion/repository/query/VoucherQueryRepository.java

**4. Vouchers & checkout evaluation · new · +170/−0**

Baseline empty-slot và candidate evaluation trong PostgreSQL trước LIMIT/OFFSET/count; sort aliases cố định; xử lý retained-voucher errors.

```diff
diff --git a/src/main/java/com/example/demo/promotion/repository/query/VoucherQueryRepository.java b/src/main/java/com/example/demo/promotion/repository/query/VoucherQueryRepository.java
new file mode 100644
--- /dev/null
+++ b/src/main/java/com/example/demo/promotion/repository/query/VoucherQueryRepository.java
@@ -0,0 +1,170 @@
+package com.example.demo.promotion.repository.query;
+
+import com.example.demo.common.exception.*;
+import com.example.demo.promotion.dto.request.VoucherFilter;
+import com.example.demo.promotion.exception.*;
+
+import jakarta.persistence.*;
+
+import org.springframework.data.domain.*;
+import org.springframework.stereotype.Repository;
+
+import java.math.BigDecimal;
+import java.time.*;
+import java.util.*;
+
+@Repository
+public class VoucherQueryRepository {
+    @PersistenceContext private EntityManager em;
+
+    public record Row(long id, BigDecimal savings) {}
+
+    public Page<Row> page(VoucherFilter f, Pageable p, Long userId, Long shopId, boolean owned) {
+        f.validate();
+        boolean evaluate =
+                Boolean.TRUE.equals(f.getApplicableToCart())
+                        || p.getSort().getOrderFor("savings") != null;
+        if (evaluate && userId == null)
+            throw new org.springframework.security.authentication
+                    .InsufficientAuthenticationException("Cart evaluation requires authentication");
+        var args = new LinkedHashMap<String, Object>();
+        args.put("now", Instant.now());
+        if (userId != null) args.put("uid", userId);
+        boolean shop = shopId != null;
+        if (shop) args.put("shop", shopId);
+        String slot = shop ? "SHOP" : "PLATFORM";
+        String shopArg = shop ? ":shop" : "cast(null as bigint)";
+        if (evaluate) {
+            String baselineSql =
+                    "select payable,eligible,problem from voucher_read_total(:uid,'"
+                            + slot
+                            + "',"
+                            + shopArg
+                            + ",cast(null as bigint),:now)";
+            Query baseline = em.createNativeQuery(baselineSql);
+            baseline.setParameter("uid", userId).setParameter("now", args.get("now"));
+            if (shop) baseline.setParameter("shop", shopId);
+            Object[] row = (Object[]) baseline.getSingleResult();
+            if (!Boolean.TRUE.equals(row[1])) contextFailure((String) row[2]);
+            args.put("baseline", row[0]);
+        }
+        String from = " from " + (shop ? "shop_vouchers" : "platform_vouchers") + " v";
+        if (owned)
+            from +=
+                    " join user_platform_vouchers a on a.platform_voucher_id=v.id and"
+                        + " a.user_id=:uid and a.quantity>0";
+        if (shop) from += " join shops s on s.id=v.shop_id";
+        if (evaluate)
+            from +=
+                    " cross join lateral voucher_read_total(:uid,'"
+                            + slot
+                            + "',"
+                            + shopArg
+                            + ",v.id,:now) e";
+        from += " where (v.valid_until is null or v.valid_until>:now)";
+        if (shop)
+            from +=
+                    " and v.shop_id=:shop and s.shop_status='ACTIVE' and (v.usage_limit is null or"
+                        + " v.usage_limit>0)";
+        if (f.getAvailability() != null)
+            from +=
+                    f.getAvailability().equals("active")
+                            ? " and (v.valid_from is null or v.valid_from<=:now)"
+                            : " and v.valid_from>:now";
+        if (f.getDiscountType() != null) {
+            from += " and v.discount_type=:kind";
+            args.put("kind", f.getDiscountType().name());
+        }
+        if (evaluate) from += " and e.eligible";
+        var map =
+                Map.of(
+                        "id",
+                        "v.id",
+                        "platformVoucher.id",
+                        "v.id",
+                        "title",
+                        "v.title",
+                        "platformVoucher.title",
+                        "v.title",
+                        "validFrom",
+                        "v.valid_from",
+                        "platformVoucher.validFrom",
+                        "v.valid_from",
+                        "validUntil",
+                        "v.valid_until",
+                        "platformVoucher.validUntil",
+                        "v.valid_until",
+                        "discountValue",
+                        "v.discount_value",
+                        "quantity",
+                        "a.quantity");
+        var order = new ArrayList<String>();
+        boolean savings = p.getSort().getOrderFor("savings") != null;
+        for (var o : p.getSort()) {
+            if (savings && !o.getProperty().equals("savings") && !o.getProperty().equals("id"))
+                throw new BusinessValidationException("Savings requires a single requested sort");
+            String key = o.getProperty();
+            if (savings && !key.equals("savings")) continue;
+            String expression = key.equals("savings") ? "(:baseline-e.payable)" : map.get(key);
+            // Shared preparation appends allocation ID; retain it as a root tie-breaker for
+            // ordinary user lists.
+            if (owned && key.equals("id")) expression = "a.id";
+            if (expression == null)
+                throw new BusinessValidationException("Unsupported sort: " + key);
+            order.add(
+                    expression
+                            + (o.isAscending() ? " asc" : " desc")
+                            + (key.endsWith("validUntil") ? " nulls last" : ""));
+        }
+        if (savings) order.add("v.id asc");
+        else if (order.isEmpty()) order.add("v.id desc");
+        String amount = evaluate ? "(:baseline-e.payable)" : "cast(null as numeric)";
+        Query q =
+                em.createNativeQuery(
+                        "select v.id,"
+                                + amount
+                                + from
+                                + " order by "
+                                + String.join(",", order)
+                                + " offset :pageOffset limit :pageSize");
+        for (var a : args.entrySet())
+            if (q.getParameters().stream().anyMatch(x -> a.getKey().equals(x.getName())))
+                q.setParameter(a.getKey(), a.getValue());
+        q.setParameter("pageOffset", p.getOffset()).setParameter("pageSize", p.getPageSize());
+        @SuppressWarnings("unchecked")
+        List<Object[]> rows = q.getResultList();
+        Query count = em.createNativeQuery("select count(*)" + from);
+        for (var a : args.entrySet())
+            if (count.getParameters().stream().anyMatch(x -> a.getKey().equals(x.getName())))
+                count.setParameter(a.getKey(), a.getValue());
+        return new PageImpl<>(
+                rows.stream()
+                        .map(x -> new Row(((Number) x[0]).longValue(), (BigDecimal) x[1]))
+                        .toList(),
+                p,
+                ((Number) count.getSingleResult()).longValue());
+    }
+
+    private void contextFailure(String problem) {
+        switch (problem) {
+            case "EMPTY_CART" ->
+                    throw new BusinessValidationException("Cart must contain selected items");
+            case "INACTIVE" -> throw new VoucherInactiveException("Retained voucher is not active");
+            case "QUOTA" ->
+                    throw new VoucherQuotaExceededException("Retained voucher quota exceeded");
+            case "ALLOCATION" ->
+                    throw new ResourceNotFoundException("User platform voucher not found");
+            case "INACTIVE_ITEM" ->
+                    throw new ResourceNotFoundException("Product variant not found");
+            case "INVALID_PRICE" ->
+                    throw new com.example.demo.catalog.exception.InvalidProductPriceException(
+                            "Product variant price is invalid");
+            case "STOCK" ->
+                    throw new com.example.demo.catalog.exception.InsufficientStockException(
+                            "Quantity exceeds available stock");
+            default ->
+                    throw new VoucherNotApplicableException(
+                            "Retained voucher does not discount this checkout");
+        }
+    }
+}
```
- [src/main/java/com/example/demo/promotion/service/PlatformVoucherService.java](#file-053) — Bổ sung contract voucher list có filter và cart context; giữ contract cũ.

<a id="file-053"></a>
## src/main/java/com/example/demo/promotion/service/PlatformVoucherService.java

**4. Vouchers & checkout evaluation · modified · +2/−0**

Bổ sung contract voucher list có filter và cart context; giữ contract cũ.

```diff
diff --git a/src/main/java/com/example/demo/promotion/service/PlatformVoucherService.java b/src/main/java/com/example/demo/promotion/service/PlatformVoucherService.java
--- a/src/main/java/com/example/demo/promotion/service/PlatformVoucherService.java
+++ b/src/main/java/com/example/demo/promotion/service/PlatformVoucherService.java
@@ -8,8 +8,10 @@
 import java.util.Map;
 import org.springframework.data.domain.Pageable;
 
 public interface PlatformVoucherService {
+    com.example.demo.common.response.PageResponse<com.example.demo.promotion.dto.response.PlatformVoucherSummaryResponse> getFilteredVouchers(Long userId, Long shopId, org.springframework.data.domain.Pageable pageable, com.example.demo.promotion.dto.request.VoucherFilter filter);
+
     PlatformVoucher getPlatformVoucherEntityForUpdate(Long voucherId);
 
     PageResponse<PlatformVoucherSummaryResponse> getPlatformVouchers(Pageable pageable);
```
- [src/main/java/com/example/demo/promotion/service/ShopVoucherService.java](#file-054) — Bổ sung contract voucher list có filter và cart context; giữ contract cũ.

<a id="file-054"></a>
## src/main/java/com/example/demo/promotion/service/ShopVoucherService.java

**4. Vouchers & checkout evaluation · modified · +2/−0**

Bổ sung contract voucher list có filter và cart context; giữ contract cũ.

```diff
diff --git a/src/main/java/com/example/demo/promotion/service/ShopVoucherService.java b/src/main/java/com/example/demo/promotion/service/ShopVoucherService.java
--- a/src/main/java/com/example/demo/promotion/service/ShopVoucherService.java
+++ b/src/main/java/com/example/demo/promotion/service/ShopVoucherService.java
@@ -8,8 +8,10 @@
 import java.util.Map;
 import org.springframework.data.domain.Pageable;
 
 public interface ShopVoucherService {
+    com.example.demo.common.response.PageResponse<com.example.demo.promotion.dto.response.ShopVoucherSummaryResponse> getFilteredVouchers(Long userId, Long shopId, org.springframework.data.domain.Pageable pageable, com.example.demo.promotion.dto.request.VoucherFilter filter);
+
     ShopVoucher getShopVoucherEntityForUpdate(Long shopId, Long voucherId);
 
     PageResponse<ShopVoucherSummaryResponse> getShopVouchers(Long shopId, Pageable pageable);
```
- [src/main/java/com/example/demo/promotion/service/UserPlatformVoucherService.java](#file-055) — Bổ sung contract voucher list có filter và cart context; giữ contract cũ.

<a id="file-055"></a>
## src/main/java/com/example/demo/promotion/service/UserPlatformVoucherService.java

**4. Vouchers & checkout evaluation · modified · +2/−0**

Bổ sung contract voucher list có filter và cart context; giữ contract cũ.

```diff
diff --git a/src/main/java/com/example/demo/promotion/service/UserPlatformVoucherService.java b/src/main/java/com/example/demo/promotion/service/UserPlatformVoucherService.java
--- a/src/main/java/com/example/demo/promotion/service/UserPlatformVoucherService.java
+++ b/src/main/java/com/example/demo/promotion/service/UserPlatformVoucherService.java
@@ -7,8 +7,10 @@
 import java.util.Optional;
 import org.springframework.data.domain.Pageable;
 
 public interface UserPlatformVoucherService {
+    com.example.demo.common.response.PageResponse<com.example.demo.promotion.dto.response.PlatformVoucherSummaryResponse> getFilteredVouchers(Long userId, Long shopId, org.springframework.data.domain.Pageable pageable, com.example.demo.promotion.dto.request.VoucherFilter filter);
+
     UserPlatformVoucher getUserPlatformVoucherEntityForUpdate(Long userId, Long voucherId);
 
     PageResponse<PlatformVoucherSummaryResponse> getPlatformVouchers(Long userId, Pageable pageable);
```
- [src/main/java/com/example/demo/promotion/service/impl/PlatformVoucherServiceImpl.java](#file-056) — Điều phối filtered voucher page, batch hydrate entities/usage, thêm cartEvaluation chỉ khi yêu cầu contextual evaluation.

<a id="file-056"></a>
## src/main/java/com/example/demo/promotion/service/impl/PlatformVoucherServiceImpl.java

**4. Vouchers & checkout evaluation · modified · +33/−1**

Điều phối filtered voucher page, batch hydrate entities/usage, thêm cartEvaluation chỉ khi yêu cầu contextual evaluation.

```diff
diff --git a/src/main/java/com/example/demo/promotion/service/impl/PlatformVoucherServiceImpl.java b/src/main/java/com/example/demo/promotion/service/impl/PlatformVoucherServiceImpl.java
--- a/src/main/java/com/example/demo/promotion/service/impl/PlatformVoucherServiceImpl.java
+++ b/src/main/java/com/example/demo/promotion/service/impl/PlatformVoucherServiceImpl.java
@@ -32,8 +32,40 @@
 
     private final PlatformVoucherRepository repository;
     private final PlatformVoucherConverter converter;
 
+    @org.springframework.beans.factory.annotation.Autowired
+    private com.example.demo.promotion.repository.query.VoucherQueryRepository voucherQueries;
+
+    @Override
+    @Transactional(readOnly = true)
+    public com.example.demo.common.response.PageResponse<
+                    com.example.demo.promotion.dto.response.PlatformVoucherSummaryResponse>
+            getFilteredVouchers(
+                    Long userId,
+                    Long shopId,
+                    Pageable pageable,
+                    com.example.demo.promotion.dto.request.VoucherFilter filter) {
+
+        var page=voucherQueries.page(filter,pageable,userId,shopId,false);
+        var ids=page.stream().map(com.example.demo.promotion.repository.query.VoucherQueryRepository.Row::id).toList();
+        var counts=getRedemptionCounts(ids);
+        var result=new java.util.ArrayList<com.example.demo.promotion.dto.response.PlatformVoucherSummaryResponse>();
+        var entities=repository.findAllById(ids).stream().collect(java.util.stream.Collectors.toMap(e->e.getId(),e->e));
+        for (var row : page) {
+            var entity = entities.get(row.id());
+            var response = converter.toSummaryResponse(entity, counts.getOrDefault(row.id(), 0L));
+            if (row.savings() != null) {
+                response.setAvailable(true);
+                response.setCartEvaluation(
+                        new com.example.demo.promotion.dto.response.CartEvaluationResponse(
+                                true, row.savings(), "VND"));
+            }
+            result.add(response);
+        }
+        return PageConverter.toResponse(page,result);
+    }
+
     @Override
     @Transactional
     public PlatformVoucher getPlatformVoucherEntityForUpdate(Long voucherId) {
         PlatformVoucher voucher = repository
@@ -54,9 +86,9 @@
     @Override
     @Transactional(readOnly = true)
     public PageResponse<PlatformVoucherSummaryResponse> getPlatformVouchers(Pageable pageable) {
         Page<PlatformVoucher> vouchers =
-            repository.findByValidUntilIsNullOrValidUntilGreaterThanEqual(Instant.now(), pageable);
+            repository.findByValidUntilIsNullOrValidUntilGreaterThan(Instant.now(), pageable);
         Map<Long, Long> counts = getRedemptionCounts(
             vouchers.stream().map(PlatformVoucher::getId).toList()
         );
         return PageConverter.toResponse(vouchers, converter.toSummaryResponseList(vouchers.getContent(), counts));
```
- [src/main/java/com/example/demo/promotion/service/impl/ShopVoucherServiceImpl.java](#file-057) — Điều phối filtered voucher page, batch hydrate entities/usage, thêm cartEvaluation chỉ khi yêu cầu contextual evaluation.

<a id="file-057"></a>
## src/main/java/com/example/demo/promotion/service/impl/ShopVoucherServiceImpl.java

**4. Vouchers & checkout evaluation · modified · +32/−0**

Điều phối filtered voucher page, batch hydrate entities/usage, thêm cartEvaluation chỉ khi yêu cầu contextual evaluation.

```diff
diff --git a/src/main/java/com/example/demo/promotion/service/impl/ShopVoucherServiceImpl.java b/src/main/java/com/example/demo/promotion/service/impl/ShopVoucherServiceImpl.java
--- a/src/main/java/com/example/demo/promotion/service/impl/ShopVoucherServiceImpl.java
+++ b/src/main/java/com/example/demo/promotion/service/impl/ShopVoucherServiceImpl.java
@@ -34,8 +34,40 @@
 
     private final ShopVoucherRepository repository;
     private final ShopVoucherConverter converter;
     private final ShopService shopService;
+
+    @org.springframework.beans.factory.annotation.Autowired
+    private com.example.demo.promotion.repository.query.VoucherQueryRepository voucherQueries;
+
+    @Override
+    @Transactional(readOnly = true)
+    public com.example.demo.common.response.PageResponse<
+                    com.example.demo.promotion.dto.response.ShopVoucherSummaryResponse>
+            getFilteredVouchers(
+                    Long userId,
+                    Long shopId,
+                    Pageable pageable,
+                    com.example.demo.promotion.dto.request.VoucherFilter filter) {
+        shopService.getShopEntity(shopId);
+        var page=voucherQueries.page(filter,pageable,userId,shopId,false);
+        var ids=page.stream().map(com.example.demo.promotion.repository.query.VoucherQueryRepository.Row::id).toList();
+        var counts=getRedemptionCounts(ids);
+        var result=new java.util.ArrayList<com.example.demo.promotion.dto.response.ShopVoucherSummaryResponse>();
+        var entities=repository.findAllById(ids).stream().collect(java.util.stream.Collectors.toMap(e->e.getId(),e->e));
+        for (var row : page) {
+            var entity = entities.get(row.id());
+            var response = converter.toSummaryResponse(entity, counts.getOrDefault(row.id(), 0L));
+            if (row.savings() != null) {
+                response.setAvailable(true);
+                response.setCartEvaluation(
+                        new com.example.demo.promotion.dto.response.CartEvaluationResponse(
+                                true, row.savings(), "VND"));
+            }
+            result.add(response);
+        }
+        return PageConverter.toResponse(page,result);
+    }
 
     @Override
     @Transactional
     public ShopVoucher getShopVoucherEntityForUpdate(Long shopId, Long voucherId) {
```
- [src/main/java/com/example/demo/promotion/service/impl/UserPlatformVoucherServiceImpl.java](#file-058) — Điều phối filtered voucher page, batch hydrate entities/usage, thêm cartEvaluation chỉ khi yêu cầu contextual evaluation.

<a id="file-058"></a>
## src/main/java/com/example/demo/promotion/service/impl/UserPlatformVoucherServiceImpl.java

**4. Vouchers & checkout evaluation · modified · +36/−2**

Điều phối filtered voucher page, batch hydrate entities/usage, thêm cartEvaluation chỉ khi yêu cầu contextual evaluation.

```diff
diff --git a/src/main/java/com/example/demo/promotion/service/impl/UserPlatformVoucherServiceImpl.java b/src/main/java/com/example/demo/promotion/service/impl/UserPlatformVoucherServiceImpl.java
--- a/src/main/java/com/example/demo/promotion/service/impl/UserPlatformVoucherServiceImpl.java
+++ b/src/main/java/com/example/demo/promotion/service/impl/UserPlatformVoucherServiceImpl.java
@@ -3,9 +3,8 @@
 import com.example.demo.common.converter.PageConverter;
 import com.example.demo.common.exception.ResourceNotFoundException;
 import com.example.demo.common.response.PageResponse;
 import com.example.demo.promotion.converter.UserPlatformVoucherConverter;
-import com.example.demo.promotion.dto.response.PlatformVoucherDetailResponse;
 import com.example.demo.promotion.dto.response.PlatformVoucherSummaryResponse;
 import com.example.demo.promotion.entity.UserPlatformVoucher;
 import com.example.demo.promotion.repository.UserPlatformVoucherRepository;
 import com.example.demo.promotion.service.PlatformVoucherService;
@@ -15,9 +14,8 @@
 import com.example.demo.user.service.UserService;
 import jakarta.persistence.EntityManager;
 import jakarta.persistence.PersistenceContext;
 import java.time.Instant;
-import java.util.List;
 import java.util.Map;
 import java.util.Optional;
 import lombok.RequiredArgsConstructor;
 import org.springframework.data.domain.Page;
@@ -36,8 +34,44 @@
     private final UserPlatformVoucherConverter converter;
     private final UserService userService;
     private final PlatformVoucherService platformVoucherService;
     private final UserPlatformVoucherValidator userPlatformVoucherValidator;
+
+    @org.springframework.beans.factory.annotation.Autowired
+    private com.example.demo.promotion.repository.query.VoucherQueryRepository voucherQueries;
+
+    @Override
+    @Transactional(readOnly = true)
+    public com.example.demo.common.response.PageResponse<
+                    com.example.demo.promotion.dto.response.PlatformVoucherSummaryResponse>
+            getFilteredVouchers(
+                    Long userId,
+                    Long shopId,
+                    Pageable pageable,
+                    com.example.demo.promotion.dto.request.VoucherFilter filter) {
+        userService.getUserEntity(userId);
+        var page=voucherQueries.page(filter,pageable,userId,shopId,true);
+        var ids=page.stream().map(com.example.demo.promotion.repository.query.VoucherQueryRepository.Row::id).toList();
+        var counts=platformVoucherService.getRedemptionCounts(ids);
+        var result=new java.util.ArrayList<com.example.demo.promotion.dto.response.PlatformVoucherSummaryResponse>();
+        var entities =
+                repository.findByUserIdAndPlatformVoucherIdIn(userId, ids).stream()
+                        .collect(
+                                java.util.stream.Collectors.toMap(
+                                        e -> e.getPlatformVoucher().getId(), e -> e));
+        for (var row : page) {
+            var entity = entities.get(row.id());
+            var response = converter.toSummaryResponse(entity, counts.getOrDefault(row.id(), 0L));
+            if (row.savings() != null) {
+                response.setAvailable(true);
+                response.setCartEvaluation(
+                        new com.example.demo.promotion.dto.response.CartEvaluationResponse(
+                                true, row.savings(), "VND"));
+            }
+            result.add(response);
+        }
+        return PageConverter.toResponse(page,result);
+    }
 
     @Override
     @Transactional
     public UserPlatformVoucher getUserPlatformVoucherEntityForUpdate(Long userId, Long voucherId) {
```
- [src/main/java/com/example/demo/promotion/util/VoucherUtils.java](#file-059) — Thống nhất expiry end-exclusive: now phải nhỏ hơn validUntil.

<a id="file-059"></a>
## src/main/java/com/example/demo/promotion/util/VoucherUtils.java

**4. Vouchers & checkout evaluation · modified · +2/−2**

Thống nhất expiry end-exclusive: now phải nhỏ hơn validUntil.

```diff
diff --git a/src/main/java/com/example/demo/promotion/util/VoucherUtils.java b/src/main/java/com/example/demo/promotion/util/VoucherUtils.java
--- a/src/main/java/com/example/demo/promotion/util/VoucherUtils.java
+++ b/src/main/java/com/example/demo/promotion/util/VoucherUtils.java
@@ -12,9 +12,9 @@
     public static boolean isActive(Instant validFrom, Instant validUntil) {
         Instant now = Instant.now();
         return (
             (validFrom == null || !validFrom.isAfter(now)) &&
-            (validUntil == null || !validUntil.isBefore(now))
+            (validUntil == null || validUntil.isAfter(now))
         );
     }
 
     public static Long getRemainingSeconds(Instant validFrom, Instant validUntil) {
@@ -24,9 +24,9 @@
         return Math.max(Duration.between(Instant.now(), validUntil).getSeconds(), 0L);
     }
 
     public static boolean isNotExpired(Instant validUntil, Instant now) {
-        return validUntil == null || !validUntil.isBefore(now);
+        return validUntil == null || validUntil.isAfter(now);
     }
 
     public static boolean hasRemainingUsage(Integer usageLimit, long usedCount) {
         return usageLimit == null || usedCount < usageLimit;
```
- [src/main/resources/db/migration/V11__product_first_publication.sql](#file-061) — Forward migration timestamp/history marker; trigger bao phủ cả ORM lẫn SQL imports, không bịa publication dates lịch sử.

<a id="file-061"></a>
## src/main/resources/db/migration/V11__product_first_publication.sql

**5. Database migrations · new · +17/−0**

Forward migration timestamp/history marker; trigger bao phủ cả ORM lẫn SQL imports, không bịa publication dates lịch sử.

```diff
diff --git a/src/main/resources/db/migration/V11__product_first_publication.sql b/src/main/resources/db/migration/V11__product_first_publication.sql
new file mode 100644
--- /dev/null
+++ b/src/main/resources/db/migration/V11__product_first_publication.sql
@@ -0,0 +1,17 @@
+-- Historical rows must not appear newly published after upgrade.
+ALTER TABLE products ADD COLUMN first_published_at TIMESTAMPTZ;
+ALTER TABLE products ADD COLUMN publication_history_unknown BOOLEAN NOT NULL DEFAULT TRUE;
+ALTER TABLE products ALTER COLUMN publication_history_unknown SET DEFAULT FALSE;
+
+-- Also cover SQL imports and bulk updates that bypass entity lifecycle callbacks.
+CREATE FUNCTION record_product_first_publication() RETURNS TRIGGER LANGUAGE plpgsql AS $$
+BEGIN
+ IF TG_OP='UPDATE' AND OLD.first_published_at IS NOT NULL THEN
+  NEW.first_published_at:=OLD.first_published_at;
+ ELSIF NOT NEW.publication_history_unknown AND NEW.first_published_at IS NULL AND NEW.product_status='ACTIVE' THEN
+  NEW.first_published_at:=CURRENT_TIMESTAMP;
+ END IF;
+ RETURN NEW;
+END $$;
+CREATE TRIGGER product_first_publication BEFORE INSERT OR UPDATE ON products
+FOR EACH ROW EXECUTE FUNCTION record_product_first_publication();
```
- [src/main/resources/db/migration/V12__voucher_read_evaluation.sql](#file-062) — Hàm read-only tính checkout total và discount chính xác: quotas, allocation, minimum, cap, rounding, stacking và slot replacement; không side effects.

<a id="file-062"></a>
## src/main/resources/db/migration/V12__voucher_read_evaluation.sql

**5. Database migrations · new · +57/−0**

Hàm read-only tính checkout total và discount chính xác: quotas, allocation, minimum, cap, rounding, stacking và slot replacement; không side effects.

```diff
diff --git a/src/main/resources/db/migration/V12__voucher_read_evaluation.sql b/src/main/resources/db/migration/V12__voucher_read_evaluation.sql
new file mode 100644
--- /dev/null
+++ b/src/main/resources/db/migration/V12__voucher_read_evaluation.sql
@@ -0,0 +1,57 @@
+-- Read-only numeric calculation equivalent to VoucherDiscountCalculator (HALF_UP for nonnegative values).
+CREATE FUNCTION voucher_read_discount(base NUMERIC, kind TEXT, value NUMERIC, minimum NUMERIC, cap NUMERIC)
+RETURNS NUMERIC LANGUAGE SQL IMMUTABLE AS $$
+ SELECT CASE WHEN base<=0 OR (minimum IS NOT NULL AND base<minimum) OR kind IS NULL OR value IS NULL OR value<0 OR cap<0 THEN 0
+ ELSE greatest(0,least(base,coalesce(cap,base),CASE WHEN kind='PERCENTAGE' THEN round(base*value/100,2) ELSE value END)) END
+$$;
+
+-- p_slot: PLATFORM replaces platform voucher, SHOP replaces only p_shop's selection.
+-- Null candidate is the empty-slot baseline. No cart writes, locks, redemption or reservation.
+CREATE FUNCTION voucher_read_total(p_user BIGINT, p_slot TEXT, p_shop BIGINT, p_candidate BIGINT, p_now TIMESTAMPTZ)
+RETURNS TABLE(payable NUMERIC, eligible BOOLEAN, problem TEXT) LANGUAGE plpgsql STABLE AS $$
+DECLARE cart_key BIGINT; platform_key BIGINT; shop_key BIGINT; shop_row RECORD;
+ v RECORD; base NUMERIC; subtotal NUMERIC; discount NUMERIC; total NUMERIC:=0; remaining NUMERIC:=0;
+ selected_count BIGINT; allocation INTEGER; usage BIGINT;
+BEGIN
+ SELECT id,platform_voucher_id INTO cart_key,platform_key FROM carts WHERE user_id=p_user;
+ SELECT count(*) INTO selected_count FROM cart_items WHERE cart_id=cart_key AND is_selected;
+ IF selected_count=0 THEN RETURN QUERY SELECT 0::NUMERIC,false,'EMPTY_CART'::TEXT; RETURN; END IF;
+ -- Checkout rejects unavailable selected items instead of silently dropping them.
+ IF EXISTS(SELECT 1 FROM cart_items ci JOIN product_variants pv ON pv.id=ci.product_variant_id JOIN products pr ON pr.id=pv.product_id JOIN shops sh ON sh.id=pr.shop_id WHERE ci.cart_id=cart_key AND ci.is_selected AND (pr.product_status<>'ACTIVE' OR sh.shop_status<>'ACTIVE')) THEN
+ RETURN QUERY SELECT 0::NUMERIC,false,'INACTIVE_ITEM'::TEXT; RETURN; END IF;
+ IF EXISTS(SELECT 1 FROM cart_items ci JOIN product_variants pv ON pv.id=ci.product_variant_id WHERE ci.cart_id=cart_key AND ci.is_selected AND (pv.selling_price IS NULL OR pv.selling_price<0)) THEN
+ RETURN QUERY SELECT 0::NUMERIC,false,'INVALID_PRICE'::TEXT; RETURN; END IF;
+ IF EXISTS(SELECT 1 FROM cart_items ci JOIN product_variants pv ON pv.id=ci.product_variant_id LEFT JOIN inventories i ON i.product_variant_id=pv.id WHERE ci.cart_id=cart_key AND ci.is_selected AND coalesce(i.on_hand_quantity-i.reserved_quantity,0)<ci.quantity) THEN
+ RETURN QUERY SELECT 0::NUMERIC,false,'STOCK'::TEXT; RETURN; END IF;
+ IF p_slot='PLATFORM' THEN platform_key:=p_candidate; END IF;
+ IF p_slot='SHOP' AND NOT EXISTS(SELECT 1 FROM cart_items ci JOIN product_variants pv ON pv.id=ci.product_variant_id JOIN products pr ON pr.id=pv.product_id WHERE ci.cart_id=cart_key AND ci.is_selected AND pr.shop_id=p_shop) THEN
+ RETURN QUERY SELECT 0::NUMERIC,false,'NOT_APPLICABLE'::TEXT; RETURN; END IF;
+ FOR shop_row IN SELECT pr.shop_id,sum(pv.selling_price*ci.quantity) AS subtotal FROM cart_items ci JOIN product_variants pv ON pv.id=ci.product_variant_id JOIN products pr ON pr.id=pv.product_id WHERE ci.cart_id=cart_key AND ci.is_selected GROUP BY pr.shop_id LOOP
+  subtotal:=shop_row.subtotal; discount:=0; shop_key:=NULL;
+  SELECT csv.shop_voucher_id INTO shop_key FROM cart_shop_vouchers csv JOIN shop_vouchers sv ON sv.id=csv.shop_voucher_id WHERE csv.cart_id=cart_key AND sv.shop_id=shop_row.shop_id ORDER BY csv.id LIMIT 1;
+  IF p_slot='SHOP' AND shop_row.shop_id=p_shop THEN shop_key:=p_candidate; END IF;
+  IF shop_key IS NOT NULL THEN
+   SELECT * INTO v FROM shop_vouchers WHERE id=shop_key;
+   IF v.valid_from>p_now OR v.valid_until<=p_now THEN RETURN QUERY SELECT 0::NUMERIC,false,'INACTIVE'::TEXT; RETURN; END IF;
+   SELECT count(*) INTO usage FROM shop_voucher_redemptions WHERE shop_voucher_id=shop_key;
+   IF v.usage_limit IS NOT NULL AND usage>=v.usage_limit THEN RETURN QUERY SELECT 0::NUMERIC,false,'QUOTA'::TEXT; RETURN; END IF;
+   discount:=voucher_read_discount(subtotal,v.discount_type,v.discount_value,v.minimum_spend,v.maximum_discount);
+   IF discount<=0 THEN RETURN QUERY SELECT 0::NUMERIC,false,'NOT_APPLICABLE'::TEXT; RETURN; END IF;
+  END IF;
+  remaining:=remaining+subtotal-discount;
+  -- Shipping is the existing fixed checkout fee per selected shop; it cancels in savings.
+  total:=total+subtotal-discount+10000;
+ END LOOP;
+ IF platform_key IS NOT NULL THEN
+  SELECT * INTO v FROM platform_vouchers WHERE id=platform_key;
+  IF v.valid_from>p_now OR v.valid_until<=p_now THEN RETURN QUERY SELECT 0::NUMERIC,false,'INACTIVE'::TEXT; RETURN; END IF;
+  SELECT count(*) INTO usage FROM platform_voucher_redemptions WHERE platform_voucher_id=platform_key;
+  IF v.usage_limit IS NOT NULL AND usage>=v.usage_limit THEN RETURN QUERY SELECT 0::NUMERIC,false,'QUOTA'::TEXT; RETURN; END IF;
+  SELECT quantity INTO allocation FROM user_platform_vouchers WHERE user_id=p_user AND platform_voucher_id=platform_key;
+  IF coalesce(allocation,0)<=0 THEN RETURN QUERY SELECT 0::NUMERIC,false,'ALLOCATION'::TEXT; RETURN; END IF;
+  discount:=voucher_read_discount(remaining,v.discount_type,v.discount_value,v.minimum_spend,v.maximum_discount);
+  IF discount<=0 THEN RETURN QUERY SELECT 0::NUMERIC,false,'NOT_APPLICABLE'::TEXT; RETURN; END IF;
+  total:=total-discount;
+ END IF;
+ RETURN QUERY SELECT total,true,NULL::TEXT;
+END $$;
```
- [src/main/resources/db/migration/V13__latest_payment_lookup_index.sql](#file-063) — Index payments(order_id, id DESC), được chọn sau EXPLAIN trên 10.001 attempts.

<a id="file-063"></a>
## src/main/resources/db/migration/V13__latest_payment_lookup_index.sql

**5. Database migrations · new · +2/−0**

Index payments(order_id, id DESC), được chọn sau EXPLAIN trên 10.001 attempts.

```diff
diff --git a/src/main/resources/db/migration/V13__latest_payment_lookup_index.sql b/src/main/resources/db/migration/V13__latest_payment_lookup_index.sql
new file mode 100644
--- /dev/null
+++ b/src/main/resources/db/migration/V13__latest_payment_lookup_index.sql
@@ -0,0 +1,2 @@
+-- Measured with 10,001 attempts: avoids scanning unrelated payments for each order/tab predicate.
+CREATE INDEX idx_payments_order_latest ON payments(order_id, id DESC);
```
- [src/test/java/com/example/demo/common/controller/FilterControllerTest.java](#file-064) — MVC slices: binding/validation, reject query sai trước service, response contract.

<a id="file-064"></a>
## src/test/java/com/example/demo/common/controller/FilterControllerTest.java

**6. Kiểm thử · new · +73/−0**

MVC slices: binding/validation, reject query sai trước service, response contract.

```diff
diff --git a/src/test/java/com/example/demo/common/controller/FilterControllerTest.java b/src/test/java/com/example/demo/common/controller/FilterControllerTest.java
new file mode 100644
--- /dev/null
+++ b/src/test/java/com/example/demo/common/controller/FilterControllerTest.java
@@ -0,0 +1,73 @@
+package com.example.demo.common.controller;
+
+import static org.mockito.ArgumentMatchers.*;
+import static org.mockito.Mockito.*;
+import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
+import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;
+
+import com.example.demo.catalog.controller.ProductController;
+import com.example.demo.catalog.service.ProductService;
+import com.example.demo.common.response.PageResponse;
+import com.example.demo.config.ControllerTestSupport;
+import com.example.demo.engagement.controller.ProductReviewController;
+import com.example.demo.engagement.service.ReviewService;
+import com.example.demo.order.application.OrderCommandApplicationService;
+import com.example.demo.order.controller.OrderController;
+import com.example.demo.order.service.OrderService;
+
+import org.junit.jupiter.api.Test;
+import org.springframework.boot.webmvc.test.autoconfigure.WebMvcTest;
+import org.springframework.test.context.bean.override.mockito.MockitoBean;
+
+import java.util.List;
+
+@WebMvcTest({ProductController.class, ProductReviewController.class, OrderController.class})
+class FilterControllerTest extends ControllerTestSupport {
+    @MockitoBean ProductService products;
+    @MockitoBean ReviewService reviews;
+    @MockitoBean OrderService orders;
+    @MockitoBean OrderCommandApplicationService commands;
+
+    @Test
+    void invalidAndDeferredProductParamsAreRejected() throws Exception {
+        for (String query :
+                List.of(
+                        "keyword=x",
+                        "categoryId=1",
+                        "minRating=4.5",
+                        "minRating=6",
+                        "minPrice=-1",
+                        "inStock=garbage",
+                        "minPrice=10&maxPrice=1",
+                        "size=101",
+                        "minPrice=1&minPrice=2"))
+            mvc.perform(get("/api/products?" + query)).andExpect(status().isBadRequest());
+        verifyNoInteractions(products);
+    }
+
+    @Test
+    void validProductFiltersReachService() throws Exception {
+        when(products.getProducts(any(), any()))
+                .thenReturn(new PageResponse<>(List.of(), 0, 20, 0, 0, true, true));
+        mvc.perform(get("/api/products?minRating=4&inStock=true&sort=price,asc"))
+                .andExpect(status().isOk())
+                .andExpect(jsonPath("totalElements").value(0));
+        verify(products)
+                .getProducts(
+                        any(),
+                        argThat(f -> f.getMinRating() == 4 && Boolean.TRUE.equals(f.getInStock())));
+    }
+
+    @Test
+    void conflictingOrderFiltersAndCountParamsAreRejected() throws Exception {
+        mvc.perform(get("/api/me/orders?tab=ALL&status=SHIPPED"))
+                .andExpect(status().isBadRequest());
+        mvc.perform(get("/api/me/orders/tab-counts?size=1")).andExpect(status().isBadRequest());
+    }
+
+    @Test
+    void reviewStatsRejectFilters() throws Exception {
+        mvc.perform(get("/api/products/1/reviews/statistics?rating=1"))
+                .andExpect(status().isBadRequest());
+    }
+}
```
- [src/test/java/com/example/demo/common/controller/FilteringControllerIT.java](#file-065) — Real HTTP + PostgreSQL cho product, review statistics, order tabs, wishlist availability, global/owned voucher savings.

<a id="file-065"></a>
## src/test/java/com/example/demo/common/controller/FilteringControllerIT.java

**6. Kiểm thử · new · +119/−0**

Real HTTP + PostgreSQL cho product, review statistics, order tabs, wishlist availability, global/owned voucher savings.

```diff
diff --git a/src/test/java/com/example/demo/common/controller/FilteringControllerIT.java b/src/test/java/com/example/demo/common/controller/FilteringControllerIT.java
new file mode 100644
--- /dev/null
+++ b/src/test/java/com/example/demo/common/controller/FilteringControllerIT.java
@@ -0,0 +1,119 @@
+package com.example.demo.common.controller;
+
+import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
+import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;
+
+import com.example.demo.config.ApiIntegrationSupport;
+import com.example.demo.order.enums.OrderStatus;
+import com.example.demo.user.enums.PermissionName;
+
+import org.junit.jupiter.api.Test;
+
+class FilteringControllerIT extends ApiIntegrationSupport {
+    @Test
+    void globalProductFilterAndDeepEmptyPage() throws Exception {
+        Long reader = identities.user();
+        var a = products.catalog();
+        var b = products.catalog();
+        jdbc.update("update product_variants set selling_price=100 where id=?", a.variantId());
+        jdbc.update("update product_variants set selling_price=300 where id=?", b.variantId());
+        mvc.perform(
+                        get("/api/products?minPrice=200&inStock=true&sort=price,desc&size=1")
+                                .cookie(accessToken(reader)))
+                .andExpect(status().isOk())
+                .andExpect(jsonPath("$.totalElements").value(1))
+                .andExpect(jsonPath("$.content[0].id").value(b.productId()));
+        mvc.perform(get("/api/products?page=2147483647&size=100").cookie(accessToken(reader)))
+                .andExpect(status().isOk())
+                .andExpect(jsonPath("$.content.length()").value(0))
+                .andExpect(jsonPath("$.totalElements").value(2));
+    }
+
+    @Test
+    void reviewStatsStayWholeAndMismatchReturnsFieldError() throws Exception {
+        Long reader = identities.user();
+        var a = products.catalog();
+        var b = products.catalog();
+        reviews.review(orders.purchase(users.user(), a, OrderStatus.COMPLETED), 5);
+        mvc.perform(
+                        get("/api/products/"
+                                        + a.productId()
+                                        + "/reviews?rating=1&rating=5&hasImages=true&sort=rating,desc")
+                                .cookie(accessToken(reader)))
+                .andExpect(status().isOk())
+                .andExpect(jsonPath("$.content[0].variantId").value(a.variantId()));
+        mvc.perform(
+                        get("/api/products/" + a.productId() + "/reviews/statistics")
+                                .cookie(accessToken(reader)))
+                .andExpect(status().isOk())
+                .andExpect(jsonPath("$.reviewCount").value(1))
+                .andExpect(jsonPath("$.ratingCounts.5").value(1));
+        mvc.perform(
+                        get("/api/products/"
+                                        + a.productId()
+                                        + "/reviews?variantId="
+                                        + b.variantId())
+                                .cookie(accessToken(reader)))
+                .andExpect(status().isBadRequest())
+                .andExpect(jsonPath("$.fieldErrors.variantId").exists());
+    }
+
+    @Test
+    void tabsAndCountsRespectCurrentUser() throws Exception {
+        Long user = identities.user(PermissionName.ORDER_MANAGE);
+        var a = products.catalog();
+        orders.purchase(user, a, OrderStatus.COMPLETED);
+        orders.purchase(users.user(), a, OrderStatus.COMPLETED);
+        mvc.perform(get("/api/me/orders?tab=COMPLETED").cookie(accessToken(user)))
+                .andExpect(status().isOk())
+                .andExpect(jsonPath("$.totalElements").value(1));
+        mvc.perform(get("/api/me/orders/tab-counts").cookie(accessToken(user)))
+                .andExpect(status().isOk())
+                .andExpect(jsonPath("$.ALL").value(1))
+                .andExpect(jsonPath("$.COMPLETED").value(1));
+    }
+
+    @Test
+    void wishlistAvailabilityAndDeferredSearch() throws Exception {
+        Long user = identities.user(PermissionName.WISHLIST_MANAGE);
+        var a = products.catalog();
+        engagement.wishlist(user, a.productId(), java.time.Instant.now());
+        jdbc.update(
+                "update inventories set reserved_quantity=on_hand_quantity where"
+                        + " product_variant_id=?",
+                a.variantId());
+        mvc.perform(get("/api/me/wishlist").cookie(accessToken(user)))
+                .andExpect(status().isOk())
+                .andExpect(jsonPath("$.content[0].purchasable").value(false))
+                .andExpect(jsonPath("$.content[0].unavailabilityReasons[0]").value("OUT_OF_STOCK"));
+        mvc.perform(get("/api/me/wishlist?keyword=x").cookie(accessToken(user)))
+                .andExpect(status().isBadRequest());
+    }
+
+    @Test
+    void cartSavingsAndOrdinaryVoucherResponses() throws Exception {
+        Long user = identities.user(PermissionName.PLATFORM_VOUCHER_READ);
+        var a = products.catalog();
+        Long cart = carts.cart(user);
+        carts.item(cart, a.variantId(), 2, true);
+        Long voucher = vouchers.platformVoucher(null);
+        vouchers.allocation(user, voucher, 1);
+        mvc.perform(get("/api/platform-vouchers?sort=savings,desc").cookie(accessToken(user)))
+                .andExpect(status().isOk())
+                .andExpect(jsonPath("$.totalElements").value(1))
+                .andExpect(jsonPath("$.content[0].cartEvaluation.applicable").value(true))
+                .andExpect(jsonPath("$.content[0].cartEvaluation.savings").value(20))
+                .andExpect(jsonPath("$.content[0].cartEvaluation.currency").value("VND"));
+        mvc.perform(get("/api/me/platform-vouchers?sort=savings,desc").cookie(accessToken(user)))
+                .andExpect(status().isOk())
+                .andExpect(jsonPath("$.content[0].id").value(voucher))
+                .andExpect(jsonPath("$.content[0].cartEvaluation.savings").value(20));
+        mvc.perform(get("/api/platform-vouchers").cookie(accessToken(user)))
+                .andExpect(status().isOk())
+                .andExpect(jsonPath("$.content[0].cartEvaluation").doesNotExist());
+        mvc.perform(
+                        get("/api/platform-vouchers?sort=savings,desc&sort=id,asc")
+                                .cookie(accessToken(user)))
+                .andExpect(status().isBadRequest());
+    }
+}
```
- [src/test/java/com/example/demo/common/service/FilteringMigrationRepositoryIT.java](#file-066) — Test upgrade V10: giữ unknown history, activation cho row mới, reactivation giữ timestamp.

<a id="file-066"></a>
## src/test/java/com/example/demo/common/service/FilteringMigrationRepositoryIT.java

**6. Kiểm thử · new · +73/−0**

Test upgrade V10: giữ unknown history, activation cho row mới, reactivation giữ timestamp.

```diff
diff --git a/src/test/java/com/example/demo/common/service/FilteringMigrationRepositoryIT.java b/src/test/java/com/example/demo/common/service/FilteringMigrationRepositoryIT.java
new file mode 100644
--- /dev/null
+++ b/src/test/java/com/example/demo/common/service/FilteringMigrationRepositoryIT.java
@@ -0,0 +1,73 @@
+package com.example.demo.common.service;
+
+import static org.assertj.core.api.Assertions.*;
+
+import org.flywaydb.core.Flyway;
+import org.junit.jupiter.api.Test;
+import org.testcontainers.postgresql.PostgreSQLContainer;
+
+class FilteringMigrationRepositoryIT {
+    @Test
+    void v10UpgradePreservesUnknownHistoryAndTracksNewRows() throws Exception {
+        try (var db =
+                new PostgreSQLContainer(
+                        System.getProperty("test.postgres.image", "postgres:18-alpine"))) {
+            db.start();
+            Flyway.configure()
+                    .dataSource(db.getJdbcUrl(), db.getUsername(), db.getPassword())
+                    .target("10")
+                    .load()
+                    .migrate();
+            try (var connection =
+                            java.sql.DriverManager.getConnection(
+                                    db.getJdbcUrl(), db.getUsername(), db.getPassword());
+                    var sql = connection.createStatement()) {
+                sql.execute(
+                        "insert into users(id,joined_at,account_status,username)"
+                            + " values(900001,current_timestamp,'ACTIVE','historical-owner')");
+                sql.execute(
+                        "insert into shops(id,owner_id,join_date,address,shop_name,shop_status)"
+                            + " values(900001,900001,current_timestamp,'Address','Shop','ACTIVE')");
+                sql.execute("insert into categories(id,category_name) values(900001,'Category')");
+                sql.execute(
+                        "insert into products(id,shop_id,category_id,product_name,product_status)"
+                            + " values(900001,900001,900001,'Old','INACTIVE')");
+                Flyway.configure()
+                        .dataSource(db.getJdbcUrl(), db.getUsername(), db.getPassword())
+                        .load()
+                        .migrate();
+                sql.execute("update products set product_status='ACTIVE' where id=900001");
+                try (var row =
+                        sql.executeQuery(
+                                "select first_published_at,publication_history_unknown from"
+                                    + " products where id=900001")) {
+                    row.next();
+                    assertThat(row.getObject(1)).isNull();
+                    assertThat(row.getBoolean(2)).isTrue();
+                }
+                sql.execute(
+                        "insert into products(id,shop_id,category_id,product_name,product_status)"
+                            + " values(900002,900001,900001,'New','DRAFT')");
+                sql.execute("update products set product_status='ACTIVE' where id=900002");
+                Object first;
+                try (var row =
+                        sql.executeQuery(
+                                "select first_published_at,publication_history_unknown from"
+                                    + " products where id=900002")) {
+                    row.next();
+                    first = row.getObject(1);
+                    assertThat(first).isNotNull();
+                    assertThat(row.getBoolean(2)).isFalse();
+                }
+                sql.execute("update products set product_status='INACTIVE' where id=900002");
+                sql.execute("update products set product_status='ACTIVE' where id=900002");
+                try (var row =
+                        sql.executeQuery(
+                                "select first_published_at from products where id=900002")) {
+                    row.next();
+                    assertThat(row.getObject(1)).isEqualTo(first);
+                }
+            }
+        }
+    }
+}
```
- [src/test/java/com/example/demo/common/service/FilteringServiceIT.java](#file-067) — Integration PostgreSQL: same-variant, aggregates/counts, ngày, ownership/tabs, publication, voucher numeric parity và real multi-shop checkout parity, side-effect checks.

<a id="file-067"></a>
## src/test/java/com/example/demo/common/service/FilteringServiceIT.java

**6. Kiểm thử · new · +608/−0**

Integration PostgreSQL: same-variant, aggregates/counts, ngày, ownership/tabs, publication, voucher numeric parity và real multi-shop checkout parity, side-effect checks.

```diff
diff --git a/src/test/java/com/example/demo/common/service/FilteringServiceIT.java b/src/test/java/com/example/demo/common/service/FilteringServiceIT.java
new file mode 100644
--- /dev/null
+++ b/src/test/java/com/example/demo/common/service/FilteringServiceIT.java
@@ -0,0 +1,608 @@
+package com.example.demo.common.service;
+
+import static org.assertj.core.api.Assertions.*;
+
+import com.example.demo.catalog.dto.request.ProductFilter;
+import com.example.demo.catalog.entity.*;
+import com.example.demo.catalog.enums.ProductStatus;
+import com.example.demo.catalog.service.ProductService;
+import com.example.demo.config.ServiceIntegrationSupport;
+import com.example.demo.engagement.dto.request.ReviewFilter;
+import com.example.demo.engagement.service.*;
+import com.example.demo.fixture.cart.CartFixtures;
+import com.example.demo.fixture.catalog.ProductFixtures;
+import com.example.demo.fixture.engagement.*;
+import com.example.demo.fixture.order.OrderFixtures;
+import com.example.demo.fixture.promotion.VoucherFixtures;
+import com.example.demo.fixture.user.UserFixtures;
+import com.example.demo.order.dto.request.OrderFilter;
+import com.example.demo.order.enums.*;
+import com.example.demo.order.service.OrderService;
+import com.example.demo.promotion.dto.request.VoucherFilter;
+import com.example.demo.promotion.enums.DiscountType;
+import com.example.demo.promotion.repository.query.VoucherQueryRepository;
+import com.example.demo.promotion.util.VoucherDiscountCalculator;
+
+import org.junit.jupiter.api.*;
+import org.springframework.beans.factory.annotation.Autowired;
+import org.springframework.data.domain.*;
+
+import java.math.BigDecimal;
+import java.time.*;
+
+class FilteringServiceIT extends ServiceIntegrationSupport {
+    @Autowired ProductService products;
+    @Autowired ReviewService reviews;
+    @Autowired OrderService orders;
+    @Autowired WishlistService wishlist;
+    @Autowired VoucherQueryRepository voucherQueries;
+    ProductFixtures catalog;
+    UserFixtures users;
+    OrderFixtures purchases;
+    ReviewFixtures reviewFixtures;
+    VoucherFixtures vouchers;
+    CartFixtures carts;
+
+    @BeforeEach
+    void fixtures() {
+        catalog = new ProductFixtures(entityManager, transactionManager);
+        users = new UserFixtures(entityManager, transactionManager);
+        purchases = new OrderFixtures(entityManager, transactionManager);
+        reviewFixtures = new ReviewFixtures(entityManager, transactionManager);
+        vouchers = new VoucherFixtures(entityManager, transactionManager);
+        carts = new CartFixtures(entityManager, transactionManager);
+    }
+
+    Pageable page(String key, Sort.Direction direction) {
+        return PageRequest.of(0, 1, Sort.by(new Sort.Order(direction, key), Sort.Order.asc("id")));
+    }
+
+    @Test
+    void priceSortIsGlobalAndCountsAreAccurate() {
+        var a = catalog.catalog();
+        var b = catalog.catalog();
+        jdbc.update("update product_variants set selling_price=300 where id=?", a.variantId());
+        jdbc.update("update product_variants set selling_price=100 where id=?", b.variantId());
+        var f = new ProductFilter();
+        var first = products.getProducts(page("price", Sort.Direction.ASC), f);
+        var second = products.getProducts(PageRequest.of(1, 1, Sort.by("price", "id")), f);
+        assertThat(first.content().getFirst().getId()).isEqualTo(b.productId());
+        assertThat(second.content().getFirst().getId()).isEqualTo(a.productId());
+        assertThat(first.totalElements()).isEqualTo(2);
+    }
+
+    @Test
+    void priceAndStockMustMatchSameVariant() {
+        var a = catalog.catalog();
+        jdbc.update("update product_variants set selling_price=100 where id=?", a.variantId());
+        jdbc.update(
+                "update inventories set reserved_quantity=on_hand_quantity where"
+                        + " product_variant_id=?",
+                a.variantId());
+        jdbc.update(
+                "insert into product_variants(product_id,sku,selling_price) values(?,?,300)",
+                a.productId(),
+                "other-" + a.productId());
+        Long variant =
+                jdbc.queryForObject(
+                        "select id from product_variants where product_id=? and selling_price=300",
+                        Long.class,
+                        a.productId());
+        jdbc.update(
+                "insert into inventories(product_variant_id,on_hand_quantity,reserved_quantity)"
+                        + " values(?,5,0)",
+                variant);
+        var f = new ProductFilter();
+        f.setMaxPrice(new BigDecimal("200"));
+        f.setInStock(true);
+        assertThat(products.getProducts(page("price", Sort.Direction.ASC), f).content()).isEmpty();
+        f.setMaxPrice(new BigDecimal("400"));
+        assertThat(products.getProducts(page("price", Sort.Direction.ASC), f).totalElements())
+                .isEqualTo(1);
+    }
+
+    @Test
+    void ratingUsesUnroundedAverageAndUnratedLast() {
+        var rated = catalog.catalog();
+        var unrated = catalog.catalog();
+        reviewFixtures.review(purchases.purchase(users.user(), rated, OrderStatus.COMPLETED), 4);
+        assertThat(
+                        products.getProducts(
+                                        page("rating", Sort.Direction.ASC), new ProductFilter())
+                                .content()
+                                .getFirst()
+                                .getId())
+                .isEqualTo(rated.productId());
+        var f = new ProductFilter();
+        f.setMinRating(5);
+        assertThat(products.getProducts(page("rating", Sort.Direction.DESC), f).content())
+                .isEmpty();
+    }
+
+    @Test
+    void statisticsRemainProductWideAndVariantMismatchIsExplicit() {
+        var a = catalog.catalog();
+        var b = catalog.catalog();
+        reviewFixtures.review(purchases.purchase(users.user(), a, OrderStatus.COMPLETED), 1);
+        reviewFixtures.review(purchases.purchase(users.user(), a, OrderStatus.COMPLETED), 5);
+        var f = new ReviewFilter();
+        f.getRating().add(1);
+        assertThat(
+                        reviews.getReviewsForProduct(
+                                        a.productId(), page("createdAt", Sort.Direction.DESC), f)
+                                .totalElements())
+                .isEqualTo(1);
+        assertThat(reviews.getStatistics(a.productId()).reviewCount()).isEqualTo(2);
+        assertThat(reviews.getStatistics(a.productId()).ratingCounts())
+                .containsEntry(1, 1L)
+                .containsEntry(5, 1L);
+        f.setVariantId(b.variantId());
+        assertThatThrownBy(
+                        () ->
+                                reviews.getReviewsForProduct(
+                                        a.productId(), page("id", Sort.Direction.ASC), f))
+                .isInstanceOf(com.example.demo.common.exception.FilterValidationException.class);
+        f.setVariantId(Long.MAX_VALUE);
+        assertThat(
+                        reviews.getReviewsForProduct(
+                                        a.productId(), page("id", Sort.Direction.ASC), f)
+                                .content())
+                .isEmpty();
+    }
+
+    @Test
+    void reviewPresenceAndVietnamDateBoundaries() {
+        var a = catalog.catalog();
+        Long id =
+                reviewFixtures.review(
+                        purchases.purchase(users.user(), a, OrderStatus.COMPLETED), 3);
+        jdbc.update(
+                "update reviews set comment=E' \t\n ',created_at='2026-11-23T17:00:00Z' where id=?",
+                id);
+        var f = new ReviewFilter();
+        f.setHasComment(false);
+        f.setHasImages(true);
+        f.setCreatedFrom(LocalDate.of(2026, 11, 24));
+        f.setCreatedTo(LocalDate.of(2026, 11, 24));
+        assertThat(
+                        reviews.getReviewsForProduct(
+                                        a.productId(), page("id", Sort.Direction.ASC), f)
+                                .totalElements())
+                .isEqualTo(1);
+        f.setHasComment(true);
+        assertThat(
+                        reviews.getReviewsForProduct(
+                                        a.productId(), page("id", Sort.Direction.ASC), f)
+                                .totalElements())
+                .isZero();
+    }
+
+    @Test
+    void orderCountsKeepOwnershipAndIgnoreSelectedStatus() {
+        Long user = users.user();
+        var a = catalog.catalog();
+        purchases.purchase(user, a, OrderStatus.COMPLETED);
+        purchases.purchase(user, a, OrderStatus.SHIPPED);
+        purchases.purchase(users.user(), a, OrderStatus.COMPLETED);
+        var f = new OrderFilter();
+        f.getStatus().add(OrderStatus.SHIPPED);
+        assertThat(orders.getOrdersForUser(user, page("id", Sort.Direction.ASC), f).totalElements())
+                .isEqualTo(1);
+        var counts = orders.getTabCounts(user, f);
+        assertThat(counts)
+                .containsEntry(OrderTab.ALL, 2L)
+                .containsEntry(OrderTab.COMPLETED, 1L)
+                .containsEntry(OrderTab.IN_TRANSIT, 1L);
+    }
+
+    @Test
+    void unavailableWishlistRemainsVisible() {
+        Long user = users.user();
+        var a = catalog.catalog();
+        new EngagementFixtures(entityManager, transactionManager)
+                .wishlist(user, a.productId(), Instant.now());
+        jdbc.update("update products set product_status='INACTIVE' where id=?", a.productId());
+        var result =
+                wishlist.getWishlist(user, page("price", Sort.Direction.ASC), new ProductFilter());
+        assertThat(result.totalElements()).isEqualTo(1);
+        assertThat(result.content().getFirst().isPurchasable()).isFalse();
+        assertThat(result.content().getFirst().getUnavailabilityReasons())
+                .contains("PRODUCT_INACTIVE");
+    }
+
+    @Test
+    void publicationHistoryIsNotFabricated() {
+        var a = catalog.catalog();
+        assertThat(
+                        jdbc.queryForObject(
+                                "select first_published_at is not null from products where id=?",
+                                Boolean.class,
+                                a.productId()))
+                .isTrue();
+        jdbc.execute("alter table products disable trigger product_first_publication");
+        try {
+            jdbc.update(
+                    "update products set"
+                        + " first_published_at=null,publication_history_unknown=true,product_status='INACTIVE'"
+                        + " where id=?",
+                    a.productId());
+        } finally {
+            jdbc.execute("alter table products enable trigger product_first_publication");
+        }
+        inTransaction(
+                () -> {
+                    var p = entityManager.find(Product.class, a.productId());
+                    p.setProductStatus(ProductStatus.ACTIVE);
+                    entityManager.flush();
+                    return null;
+                });
+        assertThat(
+                        jdbc.queryForObject(
+                                "select first_published_at is null from products where id=?",
+                                Boolean.class,
+                                a.productId()))
+                .isTrue();
+    }
+
+    @Test
+    void databaseDiscountMatchesJavaForBoundaryInputs() {
+        for (var type : DiscountType.values())
+            for (String raw : new String[] {"0", "0.01", "1.05", "100.15", "999.99"})
+                for (String value : new String[] {"0.01", "10", "100"})
+                    for (BigDecimal cap :
+                            new BigDecimal[] {null, new BigDecimal("0.01"), new BigDecimal("50")}) {
+                        var base = new BigDecimal(raw);
+                        var v = new BigDecimal(value);
+                        var expected =
+                                VoucherDiscountCalculator.calculate(
+                                        base, type, v, BigDecimal.ZERO, cap);
+                        BigDecimal actual =
+                                jdbc.queryForObject(
+                                        "select voucher_read_discount(?,?,?,?,?)",
+                                        BigDecimal.class,
+                                        base,
+                                        type.name(),
+                                        v,
+                                        BigDecimal.ZERO,
+                                        cap);
+                        assertThat(actual).isEqualByComparingTo(expected);
+                    }
+    }
+
+    @Test
+    void platformEvaluationMatchesCheckoutCalculationWithoutWrites() {
+        Long user = users.user();
+        var a = catalog.catalog();
+        Long cart = carts.cart(user);
+        carts.item(cart, a.variantId(), 2, true);
+        Long sv = vouchers.shopVoucher(a.shopId(), null);
+        carts.shopVoucher(cart, sv);
+        Long pv = vouchers.platformVoucher(null);
+        vouchers.allocation(user, pv, 2);
+        BigDecimal price =
+                jdbc.queryForObject(
+                        "select selling_price from product_variants where id=?",
+                        BigDecimal.class,
+                        a.variantId());
+        var subtotal = price.multiply(BigDecimal.valueOf(2));
+        var shopDiscount =
+                VoucherDiscountCalculator.calculate(
+                        subtotal, DiscountType.PERCENTAGE, BigDecimal.TEN, BigDecimal.ZERO, null);
+        var expected =
+                VoucherDiscountCalculator.calculate(
+                        subtotal.subtract(shopDiscount),
+                        DiscountType.PERCENTAGE,
+                        BigDecimal.TEN,
+                        BigDecimal.ZERO,
+                        null);
+        var f = new VoucherFilter();
+        f.setApplicableToCart(true);
+        var result =
+                inTransaction(
+                        () ->
+                                voucherQueries.page(
+                                        f,
+                                        page("savings", Sort.Direction.DESC),
+                                        user,
+                                        null,
+                                        false));
+        assertThat(result.getTotalElements()).isEqualTo(1);
+        assertThat(result.getContent().getFirst().savings()).isEqualByComparingTo(expected);
+        assertThat(
+                        jdbc.queryForObject(
+                                "select quantity from user_platform_vouchers where user_id=? and"
+                                        + " platform_voucher_id=?",
+                                Integer.class,
+                                user,
+                                pv))
+                .isEqualTo(2);
+        assertThat(
+                        jdbc.queryForObject(
+                                "select count(*) from platform_voucher_redemptions", Integer.class))
+                .isZero();
+        assertThat(
+                        jdbc.queryForObject(
+                                "select reserved_quantity from inventories where"
+                                        + " product_variant_id=?",
+                                Integer.class,
+                                a.variantId()))
+                .isEqualTo(2);
+    }
+
+    @Test
+    void expiryIsExclusiveInDatabaseAndJava() {
+        Instant now = Instant.parse("2026-11-24T00:00:00Z");
+        assertThat(com.example.demo.promotion.util.VoucherUtils.isNotExpired(now, now)).isFalse();
+        assertThat(com.example.demo.promotion.util.VoucherUtils.isNotExpired(now.plusNanos(1), now))
+                .isTrue();
+    }
+
+    @Autowired com.example.demo.order.service.CheckoutService checkoutService;
+
+    @org.junit.jupiter.params.ParameterizedTest
+    @org.junit.jupiter.params.provider.CsvSource({
+        "PERCENTAGE,12.35,999,0",
+        "FIXED_AMOUNT,1.01,999,0",
+        "PERCENTAGE,100,0.01,0",
+        "FIXED_AMOUNT,999,999,0"
+    })
+    void sqlTotalMatchesActualMultiShopCheckout(
+            String kind, BigDecimal value, BigDecimal cap, BigDecimal minimum) {
+        Long user = users.user();
+        var a = catalog.catalog();
+        var b = catalog.catalog();
+        var fixture =
+                new com.example.demo.fixture.order.CheckoutFixtures(
+                        entityManager, transactionManager);
+        Long cart = fixture.cart(user);
+        jdbc.update("update product_variants set selling_price=1.05 where id=?", a.variantId());
+        jdbc.update("update product_variants set selling_price=3.17 where id=?", b.variantId());
+        fixture.item(cart, a.variantId(), 2, true);
+        fixture.item(cart, b.variantId(), 1, true);
+        Long shopVoucher = vouchers.shopVoucher(a.shopId(), null);
+        fixture.shopVoucher(cart, shopVoucher);
+        Long pv = vouchers.platformVoucher(null);
+        vouchers.allocation(user, pv, 2);
+        jdbc.update(
+                "update platform_vouchers set"
+                    + " discount_type=?,discount_value=?,maximum_discount=?,minimum_spend=? where"
+                    + " id=?",
+                kind,
+                value,
+                cap,
+                minimum,
+                pv);
+        var before =
+                jdbc.queryForMap(
+                        "select * from voucher_read_total(?,'PLATFORM',null,?,current_timestamp)",
+                        user,
+                        pv);
+        assertThat(before.get("eligible")).isEqualTo(true);
+        fixture.platformVoucher(cart, pv);
+        Long address = users.address(user, true);
+        var input = fixture.input(cart, address);
+        var checkout =
+                checkoutService.createCheckout(
+                        input.cart(),
+                        com.example.demo.testdata.cart.CartTestData.checkoutRequest(address),
+                        input.address());
+        assertThat(checkout.getPayableTotal())
+                .isEqualByComparingTo((BigDecimal) before.get("payable"));
+        BigDecimal payments =
+                jdbc.queryForObject(
+                        "select sum(p.amount) from payments p join orders o on o.id=p.order_id"
+                                + " where o.checkout_id=?",
+                        BigDecimal.class,
+                        checkout.getId());
+        assertThat(payments).isEqualByComparingTo(checkout.getPayableTotal());
+    }
+
+    @Test
+    void shopReplacementIncludesRetainedPlatformStacking() {
+        Long user = users.user();
+        var a = catalog.catalog();
+        Long cart = carts.cart(user);
+        carts.item(cart, a.variantId(), 2, true);
+        Long old = vouchers.shopVoucher(a.shopId(), null);
+        carts.shopVoucher(cart, old);
+        Long candidate = vouchers.shopVoucher(a.shopId(), null);
+        jdbc.update(
+                "update shop_vouchers set discount_type='FIXED_AMOUNT',discount_value=30 where"
+                        + " id=?",
+                candidate);
+        Long pv = vouchers.platformVoucher(null);
+        vouchers.allocation(user, pv, 1);
+        jdbc.update("update carts set platform_voucher_id=? where id=?", pv, cart);
+        var baseline =
+                jdbc.queryForMap(
+                        "select * from voucher_read_total(?,'SHOP',?,null,current_timestamp)",
+                        user,
+                        a.shopId());
+        var evaluated =
+                jdbc.queryForMap(
+                        "select * from voucher_read_total(?,'SHOP',?,?,current_timestamp)",
+                        user,
+                        a.shopId(),
+                        candidate);
+        var f = new VoucherFilter();
+        f.setApplicableToCart(true);
+        var result =
+                inTransaction(
+                        () ->
+                                voucherQueries.page(
+                                        f,
+                                        PageRequest.of(0, 10, Sort.by(Sort.Order.desc("savings"))),
+                                        user,
+                                        a.shopId(),
+                                        false));
+        var row = result.stream().filter(x -> x.id() == candidate).findFirst().orElseThrow();
+        assertThat(row.savings())
+                .isEqualByComparingTo(
+                        ((BigDecimal) baseline.get("payable"))
+                                .subtract((BigDecimal) evaluated.get("payable")));
+        assertThat(
+                        jdbc.queryForObject(
+                                "select shop_voucher_id from cart_shop_vouchers where cart_id=?",
+                                Long.class,
+                                cart))
+                .isEqualTo(old);
+    }
+
+    @Test
+    void voucherFiltersCountsAndEmptyCartErrors() {
+        Long active = vouchers.platformVoucher(null);
+        Long upcoming = vouchers.platformVoucher(null);
+        jdbc.update(
+                "update platform_vouchers set valid_from=current_timestamp+interval '1 day' where"
+                        + " id=?",
+                upcoming);
+        var f = new VoucherFilter();
+        f.setAvailability("upcoming");
+        var result =
+                inTransaction(
+                        () ->
+                                voucherQueries.page(
+                                        f, page("id", Sort.Direction.ASC), null, null, false));
+        assertThat(result.getTotalElements()).isEqualTo(1);
+        assertThat(result.getContent().getFirst().id()).isEqualTo(upcoming);
+        f.setApplicableToCart(true);
+        assertThatThrownBy(
+                        () ->
+                                inTransaction(
+                                        () ->
+                                                voucherQueries.page(
+                                                        f,
+                                                        page("savings", Sort.Direction.DESC),
+                                                        users.user(),
+                                                        null,
+                                                        false)))
+                .isInstanceOf(com.example.demo.common.exception.BusinessValidationException.class);
+    }
+
+    @Test
+    void missingPriceAndUnknownTimestampSortLast() {
+        var a = catalog.catalog();
+        var b = catalog.catalog();
+        jdbc.update("delete from inventories where product_variant_id=?", b.variantId());
+        jdbc.update("delete from product_variants where id=?", b.variantId());
+        jdbc.execute("alter table products disable trigger product_first_publication");
+        try {
+            jdbc.update(
+                    "update products set first_published_at=null,publication_history_unknown=true"
+                            + " where id=?",
+                    b.productId());
+        } finally {
+            jdbc.execute("alter table products enable trigger product_first_publication");
+        }
+        assertThat(
+                        products.getProducts(
+                                        page("price", Sort.Direction.DESC), new ProductFilter())
+                                .content()
+                                .getFirst()
+                                .getId())
+                .isEqualTo(a.productId());
+        assertThat(
+                        products.getProducts(
+                                        page("firstPublishedAt", Sort.Direction.DESC),
+                                        new ProductFilter())
+                                .content()
+                                .getFirst()
+                                .getId())
+                .isEqualTo(a.productId());
+    }
+
+    @Test
+    void paymentTabsUseLatestAttemptAndDistinguishCod() {
+        Long user = users.user();
+        var a = catalog.catalog();
+        var first = purchases.purchase(user, a, OrderStatus.PENDING);
+        var second = purchases.purchase(user, a, OrderStatus.PENDING);
+        new com.example.demo.fixture.payment.PaymentFixtures(entityManager, transactionManager)
+                .payment(first.orderId(), com.example.demo.payment.enums.PaymentStatus.FAILED);
+        new com.example.demo.fixture.payment.PaymentFixtures(entityManager, transactionManager)
+                .payment(second.orderId(), com.example.demo.payment.enums.PaymentStatus.PENDING);
+        jdbc.update(
+                "update payments set payment_method='MOMO',payment_status='FAILED' where"
+                        + " order_id=?",
+                first.orderId());
+        jdbc.update("update payments set payment_method='COD' where order_id=?", second.orderId());
+        var f = new OrderFilter();
+        f.setTab(OrderTab.AWAITING_PAYMENT);
+        assertThat(orders.getOrdersForUser(user, page("id", Sort.Direction.ASC), f).content())
+                .extracting(com.example.demo.order.dto.response.OrderSummaryResponse::getId)
+                .containsExactly(first.orderId());
+        assertThat(orders.getTabCounts(user, f)).containsEntry(OrderTab.AWAITING_SHIPMENT, 1L);
+    }
+
+    @Test
+    void measureLatestPaymentIndexOnRepresentativeAttempts() throws Exception {
+        var a = purchases.purchase(OrderStatus.PENDING);
+        var b = purchases.purchase(OrderStatus.PENDING);
+        jdbc.update(
+                "insert into payments(order_id,amount,payment_method,payment_status)"
+                        + " values(?,190,'COD','PENDING')",
+                b.orderId());
+        jdbc.update(
+                "insert into payments(order_id,amount,payment_method,payment_status) select"
+                        + " ?,190,'MOMO','FAILED' from generate_series(1,10000)",
+                a.orderId());
+        jdbc.execute("analyze payments");
+        String query =
+                "explain (analyze,buffers) select max(id) from payments where order_id="
+                        + b.orderId();
+        String before = String.join("\n", jdbc.queryForList(query, String.class));
+        jdbc.execute(
+                "create index if not exists idx_filter_payment_probe on payments(order_id,id"
+                        + " desc)");
+        try {
+            String after = String.join("\n", jdbc.queryForList(query, String.class));
+            assertThat(after).contains("Index");
+            java.nio.file.Path evidence =
+                    java.nio.file.Path.of("target/filter-payment-index-verified.txt");
+            java.nio.file.Files.createDirectories(evidence.getParent());
+            java.nio.file.Files.writeString(evidence, "BEFORE\n" + before + "\nAFTER\n" + after);
+        } finally {
+            jdbc.execute("drop index idx_filter_payment_probe");
+        }
+    }
+
+    @Test
+    void zeroNetSavingsRemainApplicableAndRetainedQuotaErrorsMatchCheckout() {
+        Long user = users.user();
+        var a = catalog.catalog();
+        Long cart = carts.cart(user);
+        carts.item(cart, a.variantId(), 2, true);
+        Long pv = vouchers.platformVoucher(null);
+        vouchers.allocation(user, pv, 2);
+        jdbc.update("update platform_vouchers set discount_value=100 where id=?", pv);
+        jdbc.update("update carts set platform_voucher_id=? where id=?", pv, cart);
+        Long sv = vouchers.shopVoucher(a.shopId(), null);
+        var f = new VoucherFilter();
+        f.setApplicableToCart(true);
+        var result =
+                inTransaction(
+                        () ->
+                                voucherQueries.page(
+                                        f,
+                                        page("savings", Sort.Direction.DESC),
+                                        user,
+                                        a.shopId(),
+                                        false));
+        assertThat(result.getContent()).hasSize(1);
+        assertThat(result.getContent().getFirst().savings()).isEqualByComparingTo(BigDecimal.ZERO);
+        carts.shopVoucher(cart, sv);
+        jdbc.update("update shop_vouchers set usage_limit=0 where id=?", sv);
+        assertThatThrownBy(
+                        () ->
+                                inTransaction(
+                                        () ->
+                                                voucherQueries.page(
+                                                        f,
+                                                        page("savings", Sort.Direction.DESC),
+                                                        user,
+                                                        null,
+                                                        false)))
+                .isInstanceOf(
+                        com.example.demo.promotion.exception.VoucherQuotaExceededException.class);
+    }
+}
```
- [src/test/java/com/example/demo/common/validation/FilterContractTest.java](#file-068) — Unit tests parameter policy, scope hoãn search/category, range, timezone và mandatory sorting.

<a id="file-068"></a>
## src/test/java/com/example/demo/common/validation/FilterContractTest.java

**6. Kiểm thử · new · +79/−0**

Unit tests parameter policy, scope hoãn search/category, range, timezone và mandatory sorting.

```diff
diff --git a/src/test/java/com/example/demo/common/validation/FilterContractTest.java b/src/test/java/com/example/demo/common/validation/FilterContractTest.java
new file mode 100644
--- /dev/null
+++ b/src/test/java/com/example/demo/common/validation/FilterContractTest.java
@@ -0,0 +1,79 @@
+package com.example.demo.common.validation;
+
+import static org.assertj.core.api.Assertions.*;
+
+import com.example.demo.catalog.dto.request.ProductFilter;
+import com.example.demo.common.pagination.SortPolicy;
+import com.example.demo.order.dto.request.OrderFilter;
+import com.example.demo.order.enums.*;
+
+import org.junit.jupiter.api.Test;
+import org.springframework.data.domain.*;
+import org.springframework.util.LinkedMultiValueMap;
+
+import java.math.BigDecimal;
+import java.time.*;
+import java.util.*;
+
+class FilterContractTest {
+    @Test
+    void rejectsDeferredSearchAndCategory() {
+        for (String key : List.of("keyword", "categoryId", "orderNumber", "productName")) {
+            var p = new LinkedMultiValueMap<String, String>();
+            p.add(key, "x");
+            assertThatThrownBy(
+                            () ->
+                                    FilterParameters.validate(
+                                            p,
+                                            FilterParameters.allowed("minPrice"),
+                                            Set.of("sort")))
+                    .isInstanceOf(
+                            com.example.demo.common.exception.BusinessValidationException.class);
+        }
+    }
+
+    @Test
+    void rejectsRepeatedScalarButAllowsRepeatedSort() {
+        var p = new LinkedMultiValueMap<String, String>();
+        p.add("minPrice", "1");
+        p.add("minPrice", "2");
+        assertThatThrownBy(
+                        () ->
+                                FilterParameters.validate(
+                                        p, FilterParameters.allowed("minPrice"), Set.of("sort")))
+                .isInstanceOf(RuntimeException.class);
+    }
+
+    @Test
+    void rejectsReversedRangesAndStatusTabCombination() {
+        var f = new ProductFilter();
+        f.setMinPrice(BigDecimal.TEN);
+        f.setMaxPrice(BigDecimal.ONE);
+        assertThatThrownBy(f::validate).isInstanceOf(RuntimeException.class);
+        var o = new OrderFilter();
+        o.setTab(OrderTab.ALL);
+        o.getStatus().add(OrderStatus.PENDING);
+        assertThatThrownBy(o::validate).isInstanceOf(RuntimeException.class);
+    }
+
+    @Test
+    void dateWindowIsVietnamCalendarDay() {
+        var day = LocalDate.of(2026, 11, 24);
+        assertThat(FilterParameters.start(day)).isEqualTo(Instant.parse("2026-11-23T17:00:00Z"));
+        assertThat(FilterParameters.end(day)).isEqualTo(Instant.parse("2026-11-24T17:00:00Z"));
+    }
+
+    @Test
+    void ratingTimeSortIsMandatory() {
+        var p = PageRequest.of(0, 20, Sort.by(Sort.Order.desc("rating"), Sort.Order.asc("id")));
+        var raw = new LinkedMultiValueMap<String, String>();
+        raw.add("sort", "rating,desc");
+        assertThat(
+                        SortPolicy.review(p, raw).getSort().stream()
+                                .map(Sort.Order::getProperty)
+                                .toList())
+                .containsExactly("rating", "createdAt", "id");
+        raw.add("sort", "createdAt,asc");
+        assertThatThrownBy(() -> SortPolicy.review(p, raw)).isInstanceOf(RuntimeException.class);
+    }
+}
```
- [src/test/java/com/example/demo/promotion/repository/PlatformVoucherRepositoryIT.java](#file-069) — Cập nhật tên query repository để phản ánh expiry exclusive đã duyệt.

<a id="file-069"></a>
## src/test/java/com/example/demo/promotion/repository/PlatformVoucherRepositoryIT.java

**6. Kiểm thử · modified · +2/−2**

Cập nhật tên query repository để phản ánh expiry exclusive đã duyệt.

```diff
diff --git a/src/test/java/com/example/demo/promotion/repository/PlatformVoucherRepositoryIT.java b/src/test/java/com/example/demo/promotion/repository/PlatformVoucherRepositoryIT.java
--- a/src/test/java/com/example/demo/promotion/repository/PlatformVoucherRepositoryIT.java
+++ b/src/test/java/com/example/demo/promotion/repository/PlatformVoucherRepositoryIT.java
@@ -33,9 +33,9 @@
         vouchers = new VoucherFixtures(entityManager, transactionManager);
     }
 
     @Test
-    void findByValidUntilIsNullOrValidUntilGreaterThanEqual_shouldIncludeNonExpiringAndFutureVouchersButExcludeExpiredVouchers() {
+    void findByValidUntilIsNullOrValidUntilGreaterThan_shouldIncludeNonExpiringAndFutureVouchersButExcludeExpiredVouchers() {
         Long unlimited = vouchers.platformVoucher(null);
         Long future = vouchers.platformVoucher(10);
         Long expired = vouchers.platformVoucher(10);
         Instant now = Instant.now();
@@ -49,9 +49,9 @@
             now.minus(1, ChronoUnit.DAYS).atOffset(ZoneOffset.UTC),
             expired
         );
         List<Long> ids = repository
-            .findByValidUntilIsNullOrValidUntilGreaterThanEqual(now, pageable())
+            .findByValidUntilIsNullOrValidUntilGreaterThan(now, pageable())
             .stream()
             .map(PlatformVoucher::getId)
             .toList();
```
- [src/test/java/com/example/demo/promotion/service/PlatformVoucherServiceImplTest.java](#file-070) — Cập nhật mock query expiry exclusive; giữ phạm vi unit test cũ.

<a id="file-070"></a>
## src/test/java/com/example/demo/promotion/service/PlatformVoucherServiceImplTest.java

**6. Kiểm thử · modified · +1/−1**

Cập nhật mock query expiry exclusive; giữ phạm vi unit test cũ.

```diff
diff --git a/src/test/java/com/example/demo/promotion/service/PlatformVoucherServiceImplTest.java b/src/test/java/com/example/demo/promotion/service/PlatformVoucherServiceImplTest.java
--- a/src/test/java/com/example/demo/promotion/service/PlatformVoucherServiceImplTest.java
+++ b/src/test/java/com/example/demo/promotion/service/PlatformVoucherServiceImplTest.java
@@ -57,9 +57,9 @@
     @Test
     void getPlatformVouchers_shouldIncludeUsageCountsInResponses() {
         PlatformVoucher voucher = platformVoucher();
         when(
-            platformVoucherRepository.findByValidUntilIsNullOrValidUntilGreaterThanEqual(any(), eq(pageable()))
+            platformVoucherRepository.findByValidUntilIsNullOrValidUntilGreaterThan(any(), eq(pageable()))
         ).thenReturn(page(List.of(voucher)));
         List<PlatformVoucherSummaryResponse> responses = List.of(
             new PlatformVoucherSummaryResponse()
         );
```
- [src/test/java/com/example/demo/promotion/util/VoucherUtilsTest.java](#file-071) — Thay expectation đúng tại instant expiry: hết hạn ngay tại validUntil.

<a id="file-071"></a>
## src/test/java/com/example/demo/promotion/util/VoucherUtilsTest.java

**6. Kiểm thử · modified · +2/−2**

Thay expectation đúng tại instant expiry: hết hạn ngay tại validUntil.

```diff
diff --git a/src/test/java/com/example/demo/promotion/util/VoucherUtilsTest.java b/src/test/java/com/example/demo/promotion/util/VoucherUtilsTest.java
--- a/src/test/java/com/example/demo/promotion/util/VoucherUtilsTest.java
+++ b/src/test/java/com/example/demo/promotion/util/VoucherUtilsTest.java
@@ -49,10 +49,10 @@
         assertThat(remaining >= 0 && remaining <= 90).isTrue();
     }
 
     @ParameterizedTest(name = "expiry offset in nanoseconds={0} → notExpired={1}")
-    @CsvSource(value = { "NULL, true", "0, true", "-1, false" }, nullValues = "NULL")
-    void isNotExpired_shouldIncludeExactBoundaryAndSupportNoExpiry(Long offset, boolean expected) {
+    @CsvSource(value = { "NULL, true", "0, false", "-1, false" }, nullValues = "NULL")
+    void isNotExpired_shouldExcludeExactBoundaryAndSupportNoExpiry(Long offset, boolean expected) {
         Instant now = Instant.now();
         Instant until = offset == null ? null : now.plusNanos(offset);
 
         assertThat(VoucherUtils.isNotExpired(until, now)).isEqualTo(expected);
```
- [TODOlist.md](#file-001) — Ghi implemented scope, full-suite blockers; toàn bộ searching và category filtering vẫn DEFERRED.

<a id="file-001"></a>
## TODOlist.md

**7. Tài liệu & verification · modified · +44/−3**

Ghi implemented scope, full-suite blockers; toàn bộ searching và category filtering vẫn DEFERRED.

```diff
diff --git a/TODOlist.md b/TODOlist.md
--- a/TODOlist.md
+++ b/TODOlist.md
@@ -19,17 +19,58 @@
 - [x] write CI/CD pipeline for backend service: build, test, docker image, push to registry, deploy to server and rollback.
 - [x] Rate limiting: giới hạn số lượng request theo IP, user, endpoint và các thông số khác.
 - [x] Refresh token and jwt token: cookie HttpOnly, SHA-256 hash trong PostgreSQL, rotation, thu hồi refresh session khi logout/reuse; hạn token 7 ngày mỗi lần cấp và hạn session tuyệt đối 30 ngày.
 - [x] Thu hồi access JWT trước expiry: deferred. Theo xác nhận ngày 2026-10-26, logout/reuse chỉ thu hồi refresh session; đổi mật khẩu giữ các refresh session hiện tại.
-- [ ] Complete P7 release verification for the implemented six-operation Idempotency Key scope. Implementation was explicitly authorized and performed; focused feature gates pass, while existing full-suite blockers remain. See [implementation report](docs/idempotency-implementation-report.md). This is the existing implementation task, not a new duplicate.
-- [ ] research more about pageable, sorting and filtering for list endpoints, apply it to all list endpoints more effectively.
+- [x] Complete P7 release verification for the implemented six-operation Idempotency Key scope. Implementation was explicitly authorized and performed; focused feature gates pass, while existing full-suite blockers remain. See [implementation report](docs/idempotency-implementation-report.md). This is the existing implementation task, not a new duplicate.
+- [x] research more about pageable, sorting and filtering for list endpoints, apply it to all list endpoints more effectively. Phạm vi đã được duyệt ngày 2026-11-23 theo danh sách loại trừ trong trao đổi; các mục SEARCH-FUTURE bên dưới được hoãn riêng, không thuộc phạm vi sort/filter hiện tại.
+
+**Search — All Features Deferred (updated 2026-11-24)**
+
+Các mục dưới đây là **DEFERRED / NOT PART OF THE CURRENT IMPLEMENTATION**. Chưa triển khai; không mở rộng phạm vi bằng mục nghiên cứu searching tổng quát khác trong tài liệu này.
+
+Theo yêu cầu ngày 2026-11-24, **toàn bộ tính năng searching được hoãn**, bao gồm cả basic search trước đây đã duyệt. Các quyết định search trước đây chỉ là tham khảo lịch sử, không cho phép triển khai trong scope hiện tại. Không thêm unaccent, search columns, search indexes hoặc search-specific tests trong đợt pagination/sorting/filtering này.
+
+- [ ] **SEARCH-FUTURE-03 — Basic search across approved lists · DEFERRED / NOT PART OF THE CURRENT IMPLEMENTATION.**
+  - **Phạm vi:** tìm tên sản phẩm trong global/shop product lists và wishlist; tìm shop name trong followed shops; tìm order number và product-name snapshot trong order history.
+  - **Quyết định lịch sử:** SEM-05, SEARCH-01, SEARCH-02 và các search parameters của API-05 được hoãn; SEARCH-03 chưa chọn phương án. Chuẩn hóa tiếng Việt, unaccent và search limits phải được xác nhận lại khi mở scope.
+  - **Giới hạn:** current scope không nhận keyword, orderNumber hoặc productName như search query parameters. Existing sort aliases productName/orderNumber vẫn giữ nguyên.
+  - **Phụ thuộc:** phê duyệt lại scope, matching contracts, normalization, indexes và testing trước triển khai. Review-content/voucher-code search trước đây bị loại trừ vẫn không tự động được duyệt.
+
+- [ ] **SEARCH-FUTURE-01 — Product relevance sorting · DEFERRED.**
+  - **Mô tả:** sắp xếp sản phẩm theo độ liên quan với từ khóa; chỉ áp dụng khi request có từ khóa tìm kiếm.
+  - **Động lực:** ưu tiên kết quả khớp ý định tìm kiếm thay vì chỉ dùng tên, giá hoặc ID.
+  - **Giới hạn hiện tại:** chưa có relevance ranking; basic keyword search cũng đã được hoãn theo SEARCH-FUTURE-03.
+  - **Hành vi tương lai:** ranking xác định được, có tie-breaker ổn định; tính ranking trước pagination và giữ các điều kiện visibility/filter đang áp dụng.
+  - **Phụ thuộc:** hoàn thiện keyword search, thống nhất chuẩn hóa tiếng Việt, trọng số các trường, bộ dữ liệu đánh giá và chiến lược index/query. Không mặc định bổ sung search engine bên ngoài.
+  - **Ưu tiên đề xuất:** P2 sau product search/filter cơ bản; cần phê duyệt contract ranking trước triển khai.
+
+- [ ] **SEARCH-FUTURE-02 — Autocomplete, typo correction and search suggestions · DEFERRED.**
+  - **Mô tả:** gợi ý khi gõ, gợi ý từ khóa/tìm kiếm và hỗ trợ lỗi chính tả.
+  - **Động lực:** giúp người dùng tìm sản phẩm nhanh hơn và giảm trường hợp không có kết quả do gõ sai.
+  - **Giới hạn hiện tại:** chưa có contract/API và cơ chế suggestion hoặc typo correction trong phạm vi sort/filter hiện tại.
+  - **Hành vi tương lai:** trả gợi ý có giới hạn, phù hợp quyền xem và sản phẩm hợp lệ; gợi ý sửa từ khóa rõ ràng, không âm thầm thay đổi ý định tìm kiếm; hỗ trợ chuẩn hóa tiếng Việt và kiểm soát request khi gõ.
+  - **Phụ thuộc:** basic keyword search, nguồn dữ liệu gợi ý, quy tắc fuzzy matching, giới hạn độ dài/tần suất, index và đánh giá chất lượng/độ trễ. Cá nhân hóa hoặc lưu lịch sử cần quyết định dữ liệu riêng.
+  - **Ưu tiên đề xuất:** P3 sau search cơ bản; thiết kế và phê duyệt API/UX trước triển khai.
+
+- [x] **FILTER-IMPLEMENTATION — Approved backend pagination/sorting/filtering scope implemented (2026-11-24).** Products, reviews/statistics, orders/tabs/counts, wishlist availability and cart-aware vouchers; see [implementation report](docs/pagination-filtering-implementation-report.md). Searching and category filtering remain deferred.
+- [ ] **FILTER-VERIFY-01 — Full-suite release gate blocked.** Existing user-role/voucher-detail missing-method test references block primary Maven test compilation; broader product-detail/variant regression failures also remain. Do not treat the focused feature gate as a full-suite pass. Track resolution through the existing testing-maintenance task and [report](docs/pagination-filtering-implementation-report.md).
+
+**Filtering — Deferred Features (2026-11-24)**
+
+Architecture interview decisions and implementation phases are documented in [the ADR](docs/pagination-filtering-adr.md) and [implementation plan](docs/pagination-filtering-implementation-plan.md). All architecture decisions and the final recommendation batch are approved; the user subsequently explicitly authorized implementation. Backend features are implemented, with full-suite verification blockers documented in the report. All searching and category filtering remain deferred.
+
+- [ ] **FILTER-FUTURE-01 — Product and wishlist category filtering · DEFERRED / NOT PART OF THE CURRENT IMPLEMENTATION.**
+  - **Phạm vi:** lọc theo category cho danh sách sản phẩm toàn sàn, sản phẩm của shop và wishlist; được hoãn theo yêu cầu ngày 2026-11-24.
+  - **Quyết định còn mở:** exact category, category kèm descendants hoặc danh sách category IDs chưa được phê duyệt; CAT-01 đóng mà không chọn phương án.
+  - **Điều kiện triển khai:** cần phê duyệt lại phạm vi và contract trước khi triển khai; giữ ownership, visibility, count và pagination chính xác.
+
 - [ ] research more about image storage, file upload, file download, file delete, file ownership and apply it to all endpoints and apply strategy pattern.
 - [ ] apply email and SMS service: send email, send SMS, verify email, verify phone number, handle success/failure and retry.
 - [ ] apply retry, timeout.
 - [ ] DB pooling: connection pool, max size, min idle, timeout, validation query và các thông số khác.
 - [ ] Optimize performance: query, cache, lazy loading, batch processing và các luồng xử lý nặng, solve N+1 problem, redundant data. Performance test và profiling để tìm ra bottleneck. Using analyze explain postgre,...
 - [ ] apply redis cache for frequently accessed data.
-  
+
 - [ ] apply nginx reverse proxy and SSL certificate for backend service.
 - [ ] apply searching techniques: full-text search, fuzzy search, autocomplete, highlight, filter and sort.
 - External transaction/recovery mechanisms for payment, storage, email/SMS and messaging are tracked once in **IDEM-FUTURE-02** below; do not implement them as part of current PostgreSQL-only idempotency.
 - [ ] apply security best practices: OWASP top 10, CSRF, XSS, SQL injection, input validation, output encoding, security headers, CORS, HTTPS, HSTS, CSP, rate limiting, authentication and authorization, httponly cookie, samesite, ...
```
- [docs/pagination-filtering-adr.md](#file-002) — Decision log đã duyệt, scope amendments và trách nhiệm kiến trúc.

<a id="file-002"></a>
## docs/pagination-filtering-adr.md

**7. Tài liệu & verification · new · +149/−0**

Decision log đã duyệt, scope amendments và trách nhiệm kiến trúc.

```diff
diff --git a/docs/pagination-filtering-adr.md b/docs/pagination-filtering-adr.md
new file mode 100644
--- /dev/null
+++ b/docs/pagination-filtering-adr.md
@@ -0,0 +1,149 @@
+# Pagination, sorting and filtering — architecture decision record
+
+Date: 2026-11-24. Status: architecture decisions approved, including the final recommendation batch. Remaining items are implementation verification risks, not unanswered architecture questions. Implementation explicitly authorized by the user on 2026-11-24 and now implemented in the backend; see pagination-filtering-implementation-report.md. All search and category filtering remain deferred; conflicting search examples in the implementation request do not expand scope.
+
+## Scope amendment — all searching deferred
+
+On 2026-11-24 the user deferred all searching features to TODOlist.md. This supersedes earlier search approvals: SEM-05, SEARCH-01, SEARCH-02 and search-related API-05 parameters are historical only, not current implementation approval. SEARCH-03 remains unselected and deferred. No unaccent, search-specific schema/index work or search tests belong to this implementation. Existing productName/orderNumber sort aliases remain unchanged.
+
+## Baseline and scope
+
+The backend is a domain-organized layered modular monolith. The POM declares Java 25, Spring Boot 4.1.1, Spring Data JPA, PostgreSQL, Flyway, validation and PostgreSQL Testcontainers. Controllers bind Pageable; services own transactions; repositories use derived queries, JPQL and entity graphs; converters map DTOs. Errors use ApiError, not ProblemDetail.
+
+Preserve zero-based offset pagination, default size 20, size 1–100, repeated sort syntax, public sort allowlists, strict 400 validation, PageResponse metadata and empty out-of-range pages. Preserve authentication, ownership and parent not-found behavior. Requests do not promise a cross-request snapshot. Keep collection hydration separate from root pagination. Existing pagination.md describes implemented behavior, not these future additions.
+
+Approved scope:
+
+| List | Additions |
+| --- | --- |
+| Global/shop products | Price, minimum rating and stock filters; price, completed-sales, rating, publication and review-count sorting |
+| Reviews | Ratings, variant, images, comment and date filters; rating/time ordering; variantId; separate whole-product statistics |
+| Orders | Statuses, tabs, dates, shop and latest-payment status; separate filtered tab counts |
+| Wishlist | Price, stock and rating filters; computed sorts; unavailable-entry presentation |
+| Followed shops | Retain current sorts; no new search work |
+| Platform/shop/user vouchers | Active/upcoming, discount type, cart applicability and net-savings sorting |
+
+Category filtering is deferred for global/shop products and wishlist (FILTER-FUTURE-01). All basic search is deferred under SEARCH-FUTURE-03; relevance and autocomplete/typo correction/suggestions remain SEARCH-FUTURE-01/02. Other previously excluded features are not approved and must not be added to the backlog automatically. Client scope retains URL state, page reset, selected/clear filters and helpful empty states; no frontend implementation is authorized here.
+
+## Decision log
+
+All entries below were explicitly approved in the interview unless marked deferred or pending.
+
+| ID | Decision |
+| --- | --- |
+| QRY-01 | Domain Specifications plus focused custom queries; retain simple derived/JPQL queries; justify native SQL; no Querydsl dependency |
+| SEM-01 | Same variant satisfies price and stock conditions; price sorting uses minimum qualifying variant price in either direction; cards retain full price range |
+| SEM-02 | inStock=true requires available quantity > 0; omitted/false adds no restriction; checkout revalidates |
+| SEM-03 | Unrated last in either rating direction; positive minRating excludes unrated; response retains 0.0; rating ties use reviewCount DESC, id ASC |
+| SEM-04 | firstPublishedAt; preserve on reactivation; unknown historical values null; newest firstPublishedAt DESC NULLS LAST, id DESC |
+| SEM-05 | DEFERRED / historical approval only: literal phrase substring; case/accent insensitive including đ/Đ; trim ends, preserve internal spaces; blank means no filter; escape LIKE wildcards |
+| SEM-06 | Inclusive calendar dates in Asia/Ho_Chi_Minh; convert to [first-day start, day-after-last start); either boundary optional; invalid/reversed ranges 400 |
+| ORD-01 | Payment status from latest payment, matching details; no payment matches no explicit status |
+| ORD-02 | Tab counts apply ownership and non-status filters; ignore selected tab/status, sort and pagination |
+| ORD-03 | Business tabs defined below |
+| WISH-01 | Retain unavailable saved entries, expose approved card information only; no hidden-detail access; existing deletion behavior retained |
+| VOUCH-01 | Evaluate selected saved-cart items; candidate replaces its own slot; retain others under checkout stacking rules; no reservation/consumption |
+| VOUCH-02 | Net final-payable reduction against empty candidate slot; checkout rounding; applicable-only savings ranking including zero savings; voucher ID ASC ties; no additional requested sorts |
+| API-01 | Validated domain filter DTOs separate from Pageable; retain ApiError |
+| API-02 | Reject unknown parameters, repeated scalar values, invalid enums/IDs/ranges and empty values; historical blank-keyword exception is deferred; deduplicate multi-values; valid nonexistent filter IDs yield no matches |
+| API-03 | Extend sort aliases: price, soldCount, rating, reviewCount, firstPublishedAt, savings where applicable |
+| ARCH-01 | Domain-owned query components; mandatory scope cannot be replaced by user filters; no generic query engine |
+| DATA-01 | Calculate required aggregates from source tables before paging; aggregate relationships separately; summaries deferred |
+| RESP-01 | Separate /api/products/{productId}/reviews/statistics; existing page envelope; add review variantId |
+| RESP-02 | Separate /api/me/orders/tab-counts; accepts non-status filters only |
+| API-04 | tab and explicit status mutually exclusive, otherwise 400; neither means all matching owned orders |
+| SEARCH-01 | DEFERRED / historical approval only: separate orderNumber and productName searches, AND together; literal case-insensitive order-number substring and normalized purchase-name snapshot substring |
+| CAT-01 | Closed without selecting semantics; category filters deferred |
+| DOC-01 | Dedicated ADR and phased plan; update current API guide and reconcile TODO |
+| REVIEW-01 | hasImages/hasComment true requires presence, false absence, omitted unrestricted; whitespace-only comment absent |
+| VOUCH-03 | Time-based availability=active/upcoming; single now; active includes start, excludes expiry; missing start unrestricted; expiry aligned under VOUCH-04 |
+| VOUCH-04 | Exclusive expiry everywhere: valid only while now < validUntil; align listings, previews and checkout in future implementation; null expiry remains unrestricted |
+| SORT-01 | Mandatory secondary ordering precedes client secondary fields; deduplicate; reject conflicting mandatory directions |
+| RESP-03 | Wishlist-specific DTO adds purchasable and unavailabilityReasons: OUT_OF_STOCK, PRODUCT_INACTIVE, SHOP_INACTIVE |
+| RESP-04 | Optional cartEvaluation {applicable, savings, currency}; omitted on ordinary voucher listings |
+| TEST-01 | Layered unit, binding/controller, PostgreSQL integration and representative API tests; plan/query-count review; dedicated load suite and latency targets deferred |
+| SEARCH-02 | DEFERRED / historical approval only: PostgreSQL unaccent plus explicit đ/Đ handling; verify availability/behavior; migration needed; no fuzzy engine |
+| PERF-01 | Measured targeted indexes; migrations justified by plans; additional extensions require approval |
+| REVIEW-02 | Rating ties use createdAt DESC, id ASC for either rating direction |
+| API-05 | Explicit filter names and scalar/multi-value rules below |
+| REVIEW-03 | Existing variant belonging to another product: 400 with variantId field error; nonexistent variant: empty page; missing/inaccessible path product retains 404 |
+| API-06 | Uppercase case-sensitive tabs: ALL, AWAITING_PAYMENT, AWAITING_SHIPMENT, IN_TRANSIT, AWAITING_RECEIPT_CONFIRMATION, COMPLETED; omitted means ALL; explicit ALL also conflicts with status |
+| RATING-01 | minRating accepts integers 1–5; compare unrounded average; exclude unrated whenever supplied |
+| PRICE-01 | Without price/stock filters retain missing-price products, sorting missing prices last in both directions; filters require a validly priced qualifying variant; NO_VALID_PRICE wishlist reason |
+| PUB-01 | Historical inactive products preserve unknown first publication; new products receive a timestamp on first activation |
+| VOUCH-05 | Invalid retained selections follow checkout handling in both calculations; propagate corresponding checkout errors; no saved-cart mutation |
+| VOUCH-06 | Return exact signed savings, including negative values; eligibility remains separate from financial benefit |
+| VOUCH-07 | Currency comes from checkout; return VND if backend is verified VND-only; do not introduce multi-currency support |
+| VOUCH-08 | Database evaluation/projection before pagination and counts, with checkout parity tests; report a concrete blocker before changing approach |
+| PUB-02 | Persist a migration-era publication-history-unknown marker; do not infer history from an ID cutoff |
+| RESP-05 | Explicit review statistics DTO: reviewCount, averageRating, ratingCounts, reviewsWithImagesCount, variants with variantId/reviewCount; empty defaults below |
+| SCOPE-01 | Keep additional features outside scope; ask only if a concrete constraint or contradiction blocks an approved requirement |
+
+## API contracts
+
+| List | Parameters |
+| --- | --- |
+| Products/wishlist | minPrice, maxPrice, minRating, inStock |
+| Reviews | repeated rating, variantId, hasImages, hasComment, createdFrom, createdTo |
+| Orders | repeated status, tab, placedFrom, placedTo, shopId, paymentStatus |
+| Followed shops | No new filters |
+| Vouchers | availability, discountType, applicableToCart |
+
+Repeated values are OR within a group; groups combine with AND. An existing variant belonging to another product produces 400 with a variantId field error; a nonexistent variant produces an empty page. Missing/inaccessible path products retain 404. Ratings and minRating are integers 1–5; minRating compares the unrounded average and excludes unrated products. IDs are positive and prices nonnegative. discountType uses FIXED_AMOUNT/PERCENTAGE; paymentStatus PENDING/SUCCESS/FAILED. Enum spelling is exact; availability uses lowercase active/upcoming. Tab wire values are the uppercase API-06 values; omitted means ALL, and any explicit tab conflicts with status.
+
+Computed sort aliases are allowlisted query expressions, never interpolated client SQL or assumed entity properties. Required rating secondary orders override the relative position of client secondary fields; conflicts return 400. Stable root IDs resolve remaining ties; preserve current public-ID/member-ID distinctions. Newest has its explicitly approved id DESC exception. Review date sorts retain current direction choices. Existing ordinary voucher sorts remain supported; savings accepts no additional requested sort fields. Missing prices sort last in both directions. Without price/stock filters retain missing-price products; price or stock filters require a qualifying variant with a non-null, nonnegative selling price. Products with valid prices but no matching variant are excluded, not treated as missing-price products.
+
+Order tabs:
+
+| Tab label | Predicate |
+| --- | --- |
+| All | All owned orders matching other filters |
+| Awaiting payment | PENDING order, latest payment MOMO and PENDING or FAILED |
+| Awaiting shipment | PENDING/CONFIRMED/PROCESSING excluding Awaiting payment |
+| In transit | SHIPPED |
+| Awaiting receipt confirmation | DELIVERED |
+| Completed | COMPLETED |
+
+Latest currently means highest payment ID: PaymentRepository.findFirstByOrderIdOrderByIdDesc. Do not substitute paidAt ordering. Missing payment falls through fulfillment status. Counts endpoint rejects page/size/sort/tab/status. Separate counts/statistics calls may see different committed data.
+
+Review statistics fields: reviewCount, averageRating, ratingCounts (all star levels 1–5), reviewsWithImagesCount, variants (variantId, reviewCount). With no reviews return count 0, average 0.0, zero counts for all star levels and an empty variants list. Ignore review filters, enforce existing product visibility; page totalElements is matching count. Wishlist purchasable is an availability hint, not a guarantee for every variant/quantity. Add NO_VALID_PRICE when no variant has a valid price, alongside OUT_OF_STOCK, PRODUCT_INACTIVE and SHOP_INACTIVE where applicable. Keep ordinary catalog DTO contracts separate.
+
+Cart queries require authentication (401 otherwise) and a nonempty selected cart (400 otherwise). applicableToCart=true enables evaluation; false/omitted leaves ordinary eligibility unless savings sorting is requested. Shop vouchers use the shop portion; platform vouchers use checkout-wide eligible amounts. Savings equals payable-with-empty-slot minus payable-with-candidate, recomputing both with other selections and checkout rounding. Return applicable candidates including zero and negative net savings; cartEvaluation.applicable is true. Return signed savings without clamping. Database evaluation/projection must precede page selection and matching count, verified against checkout with parity tests. Do not sort an already paged result in Java or arbitrarily truncate candidates. Invalid retained selections follow checkout handling; propagate the corresponding existing error if checkout rejects the context, without changing saved selections. Currency comes from checkout; return VND if verified VND-only, without introducing a currency model. A concrete inability to implement exact database parity must be reported before changing the approved approach.
+
+## Responsibilities and proposed classes
+
+The responsibility map below guided implementation under com.example.demo. Actual files are linked in the implementation report; internal query-row types and count maps use focused records/maps rather than introducing unnecessary wrappers.
+
+| Location | Components and responsibility |
+| --- | --- |
+| common.pagination | PaginationSupport, SortPolicy: raw validation, aliases, mandatory ordering; retain PageConverter/PageResponse |
+| common.validation | Small parameter/range validators; endpoint-specific allowed-parameter sets |
+| catalog.dto.request / catalog.repository.query | ProductFilter, ProductSpecifications, ProductQueryRepository/Impl, ProductQueryRow |
+| engagement.dto.request / engagement.repository.query | ReviewFilter, WishlistFilter; Review/WishlistSpecifications and focused queries; followed-shop search components deferred |
+| engagement.dto.response | WishlistProductResponse, ReviewStatisticsResponse; extend ReviewResponse with variantId |
+| order.dto.request / order.repository.query | OrderFilter, OrderCountFilter, OrderSpecifications, OrderQueryRepository/Impl |
+| order.dto.response | OrderTabCountsResponse |
+| promotion.dto.request / promotion.repository.query | VoucherFilter, voucher Specifications and candidate/evaluation queries |
+| promotion.dto.response / promotion.service | CartEvaluationResponse; side-effect-free cart/voucher evaluation shared with checkout calculations |
+
+Controllers bind/validate, services establish mandatory scope, repositories execute queries, converters construct responses. Query entry points require explicit ownership/visibility context. Specifications do not become a universal select/ranking engine. Aggregate query/count predicates share one definition where practical; count distinct root identities without join multiplication. Hydrate only chosen page IDs and preserve their ranking order. available stock uses Inventory.getAvailableQuantity (via ProductVariantUtils), with missing inventory treated as zero; do not subtract reservations twice.
+
+## Dependencies, database and performance
+
+Retain current managed libraries. Specifications need no new dependency. No search dependency or extension is in the current scope: unaccent is deferred. Do not introduce Querydsl, pg_trgm or external search automatically. firstPublishedAt uses Instant/TIMESTAMPTZ consistent with existing timestamp architecture. Add a forward migration for the timestamp and a persisted publication-history-unknown marker, never rewrite applied migrations or fabricate publication history. Mark migration-era rows with unknown history explicitly; reliable reconstructed dates remain usable. Newly created rows have known history and receive the timestamp on first ACTIVE publication (immediately if created ACTIVE). Historical ACTIVE and inactive unknown rows remain null on reactivation/activation unless trustworthy evidence establishes the first date. Do not use an ID cutoff to infer history.
+
+Use parameterized queries and inspect representative EXPLAIN plans. Search normalization, extension verification and search indexing are deferred. Review FK paths, owner/date queries, variant/product relations, COMPLETED sales, review groups and latest-payment lookup. Add only justified indexes. Cache/summary tables and full search systems remain deferred. No fixed latency promise without a representative dataset/environment.
+
+## Implementation verification risks and boundaries
+
+1. **Expiry conflict resolved by VOUCH-04:** VoucherUtils.isActive/isNotExpired currently include exact validUntil. The approved future change excludes that instant consistently in listings, previews and checkout. Implementation must cover all eligibility paths and boundary tests; implemented in VoucherUtils and repository/list/evaluation eligibility paths.
+2. All search matching details, parameters and normalization are deferred; do not ask for search implementation approval in the current interview.
+3. Verify migration handling across existing rows, imports and newly created products, using the approved persisted marker and forward migrations. No production data modification is authorized by documentation approval.
+4. Verify checkout currency and exact SQL evaluation parity, including invalid retained selections, quotas, minimum spends, caps, stacking and rounding. Negative savings are explicitly permitted; do not redefine applicability as positive benefit.
+5. Use representative query plans to establish database feasibility and justified indexes. No fixed performance SLA is approved. Raise only a concrete blocker before deviating from the approved architecture.
+6. Wishlist response shape is an implemented contract change; coordinate frontend consumers. Statistics fields and empty defaults are approved under RESP-05. Ordinary page envelopes remain unchanged.
+7. No unanswered architecture approval remains after the final batch. Implementation uses the approved PostgreSQL evaluation approach, a publication lifecycle trigger for SQL imports, and a measured latest-payment index. Routine class/method naming and internal implementation details follow the approved structure and project conventions. New features stay outside scope under SCOPE-01.
+
+## Validation and implementation boundary
+
+See pagination-filtering-implementation-plan.md for phases and gates. The subsequent explicit implementation request authorizes application code, migrations and tests within this approved scope. Open material choices must return to the user before being finalized.
```
- [docs/pagination-filtering-implementation-plan.md](#file-003) — Các pha P0–P5 đã implement; P6 release gate còn blocked bởi lỗi baseline.

<a id="file-003"></a>
## docs/pagination-filtering-implementation-plan.md

**7. Tài liệu & verification · new · +99/−0**

Các pha P0–P5 đã implement; P6 release gate còn blocked bởi lỗi baseline.

```diff
diff --git a/docs/pagination-filtering-implementation-plan.md b/docs/pagination-filtering-implementation-plan.md
new file mode 100644
--- /dev/null
+++ b/docs/pagination-filtering-implementation-plan.md
@@ -0,0 +1,99 @@
+# Pagination, sorting and filtering — phased implementation plan
+
+Date: 2026-11-24. Architecture decisions approved through the final recommendation batch. Implementation explicitly authorized on 2026-11-24; backend implementation complete; full-suite release verification blocked by existing failures. Approved policy and verification risks are in [the ADR](pagination-filtering-adr.md). Actual work-package status and evidence follow below; see the implementation report.
+
+Scope amendment (2026-11-24): all searching is deferred, including product/wishlist/shop names, order numbers and purchased-product names. Search approvals are historical only. No unaccent or search-specific schema/index/test changes are included. Existing name/number sorting remains supported.
+
+## P0 — [x] Completed: Verify approved contracts and feasibility
+
+Dependencies: approved ADR decisions.
+
+- Verify implementation constraints against the approved ADR; raise only concrete blocking contradictions. Expiry is exclusive consistently in listings, previews and checkout.
+- Capture existing page/error/ownership contracts and representative query plans; inspect actual indexes and existing checkout calculation boundaries.
+- Use approved uppercase tab values and explicit statistics DTO fields/defaults; review wishlist compatibility. Verify checkout currency and use VND if confirmed VND-only, without adding multi-currency support.
+- Verify approved database voucher evaluation/projection before paging and count without monetary-rule drift; retain exact signed savings, including negatives.
+
+Acceptance: no material unanswered contract question; feasible voucher query approach; any additional extension/dependency approved separately. Do not silently invent missing limits or behaviors.
+
+## P1 — [x] Completed: Shared request and ordering infrastructure
+
+Dependencies: P0.
+
+- Add domain filter DTOs and raw-parameter allowlists, repeated-scalar rejection, multi-value deduplication and field errors.
+- Extend existing pagination support with explicit computed-sort policies, mandatory secondary fields, conflict validation and ID tie-breakers.
+- Implement date-to-Instant conversion using Asia/Ho_Chi_Minh; retain page defaults and ApiError.
+
+Acceptance: controller/helper tests cover malformed and unknown parameters, range boundaries, duplicate inputs, sort conflicts, size 1/100 and out-of-range pages. Existing supported requests preserve behavior apart from explicitly approved strictness/contract changes.
+
+## P2 — [x] Completed: Schema and reusable read calculations
+
+Dependencies: P0; P1 where request integration is needed.
+
+- Add forward migration for nullable firstPublishedAt and the persisted historical-unknown marker; verify empty-schema and upgrade paths without modifying applied migrations or inferring an ID cutoff.
+- Cover first ACTIVE publication, preserved reactivation time and approved historical policy.
+- Build scoped domain predicates, independently aggregated product metrics and bounded hydration.
+- Prepare side-effect-free cart/voucher calculations shared with existing monetary rules; keep checkout writes/locks outside preview execution.
+
+Acceptance: reliable historical timestamps only; source metrics agree with existing services; no row multiplication, in-memory collection pagination, double reservation subtraction or preview writes. Currency and rounding remain consistent with checkout.
+
+## P3 — [x] Completed: Product and wishlist queries
+
+Dependencies: P1–P2.
+
+- Implement same-variant price/stock filtering, minimum-rating filtering and approved aggregate sorts before pagination.
+- Preserve catalog ACTIVE product/shop visibility, shop path scope and wishlist owner scope.
+- Add wishlist-specific purchasable/reason response under approved visibility boundaries.
+- Keep category filtering excluded.
+
+Acceptance: multi-page fixtures prove global sorting and counts; different variants cannot jointly satisfy one filter; COMPLETED quantity defines sales; unrated/null timestamps and mandatory ties follow ADR; minRating accepts integers 1–5 and compares unrounded averages; missing prices sort last and follow PRICE-01; unavailable wishlist entries expose no hidden details and include NO_VALID_PRICE where applicable. No category or search parameter is accepted in current scope.
+
+## P4 — [x] Completed: Reviews and orders
+
+Dependencies: P1–P2; may proceed independently of P3 after shared foundations.
+
+- Implement review rating/variant/image/comment/date filters, variantId and separate product-wide statistics.
+- Implement order date/shop/status/payment filters and approved mutually exclusive tab/status behavior.
+- Implement separate filtered tab counts using the approved business predicates and latest payment by ID.
+- Retain followed-shop listing and sorting unchanged; all name searching is deferred.
+
+Acceptance: test image/comment true/false/omitted, whitespace-only comments, multiple ratings, existing foreign-product variant 400 versus nonexistent variant empty page, inclusive calendar days, approved statistics fields and zero-review defaults, product-wide versus matching counts, absent/multiple payment attempts and COD/MOMO distinctions. Tab counts ignore status/tab/page/sort and enforce ownership. Explicit ALL conflicts with status. New static routes do not collide with detail routes.
+
+## P5 — [x] Completed: Vouchers
+
+Dependencies: P1–P2 and successful feasibility verification in P0.
+
+- Implement time-state and discount-type filters over existing eligibility rules.
+- Implement saved-selected-cart applicability and exact net-payable savings before limit/offset and counts.
+- Include optional cartEvaluation only for contextual queries; preserve ordinary response behavior.
+
+Acceptance: database evaluation matches checkout for percentage/fixed/cap/minimum-spend/stacking/rounding cases and invalid retained selections; slot replacement; signed positive/zero/negative savings; auth and empty-cart errors; no saved-selection mutation, quota consumption or reservations; exclusive expiry across all eligibility paths. No page-local sorting or arbitrary candidate truncation. Report concrete inability to preserve exact database parity before changing approach.
+
+## P6 — [ ] Partial / release blocked: Performance, compatibility and release review
+
+Dependencies: P3–P5.
+
+- Inspect representative EXPLAIN (ANALYZE, BUFFERS) plans on disposable representative data for page/count/ranking queries; do not run write workloads against user data.
+- Review query counts and collection hydration. Add measured indexes through forward migrations; obtain approval before additional extensions.
+- Run focused tests, existing relevant regression suites and the repository-required Maven verification gates. Record failures and distinguish new regressions from pre-existing blockers; historical test counts are not current evidence.
+- Review request/response examples with frontend consumers. Retain URL state, page reset, clear filters and empty-state requirements in the integration checklist.
+
+Acceptance: approved correctness/security/contract tests pass; no N+1 or collection-fetch paging regression in covered flows; representative plans reviewed; no unsupported latency claim. Record migration and deployment dependencies, rollback limitations, test evidence and remaining risks before release approval.
+
+## Essential testing matrix
+
+| Layer | Required evidence |
+| --- | --- |
+| Unit | Date conversion, ordering policies, range validation, deterministic discount calculations |
+| Controller | Binding, unknown/repeated params, enum/ID/range errors, ApiError, authentication and page contract |
+| PostgreSQL repositories/services | Same-variant EXISTS, independent aggregates, correct counts, null/tie ordering, latest payment, ownership/visibility |
+| API flows | Reviews and statistics; filtered order list/counts; unavailable wishlist; saved-cart voucher evaluation parity and absence of side effects |
+| Performance review | Representative plans/query counts and justified index changes; no fixed hardware-independent latency threshold |
+
+Dedicated load suite, cache/search engine, stored aggregate summaries, cursor pagination and previously excluded features are outside this plan. Category and all three deferred search groups are tracked in TODOlist.md. Further deferrals require explicit agreement.
+
+All architecture approval questions are settled by the final batch. Additional features remain outside scope; request clarification only when a concrete constraint or contradiction blocks an approved requirement (SCOPE-01). Explicit implementation authorization has been received.
+
+
+## Implementation status (2026-11-24)
+
+P0–P5 are implemented. P6 feature verification and measured payment-index review are complete; the primary full-suite build remains blocked by existing missing-method test compilation errors. Broader regression also exposes existing product-detail/variant failures. No full-suite or production release pass is claimed. Frontend URL/filter-state behavior remains an integration checklist for consumers, not a frontend implementation in this backend work package. See [verification and traceability](pagination-filtering-implementation-report.md).
```
- [docs/pagination-filtering-implementation-report.md](#file-004) — Báo cáo implementation, kiểm thử thực chạy, traceability, migrations, performance và giới hạn release.

<a id="file-004"></a>
## docs/pagination-filtering-implementation-report.md

**7. Tài liệu & verification · new · +98/−0**

Báo cáo implementation, kiểm thử thực chạy, traceability, migrations, performance và giới hạn release.

```diff
diff --git a/docs/pagination-filtering-implementation-report.md b/docs/pagination-filtering-implementation-report.md
new file mode 100644
--- /dev/null
+++ b/docs/pagination-filtering-implementation-report.md
@@ -0,0 +1,98 @@
+# Pagination, sorting and filtering — implementation and verification report
+
+Date: 2026-11-24. Backend implementation authorized and performed. All search features and category filters remain deferred. No deployment or production data changes were performed.
+
+## Outcome and work packages
+
+P0–P5 are implemented: strict domain filter binding, Specifications and custom SQL queries, publication lifecycle, computed product/wishlist ranking, reviews/statistics, order tabs/counts, and database-side cart voucher evaluation. P6 focused feature verification passes (130 executed test invocations, including 36 in five newly added test classes); the primary full-suite release gate remains blocked. This is not a full-suite or production-readiness approval.
+
+| Package | Status |
+| --- | --- |
+| P0 | Approved decisions consolidated, latest-payment selection/checkout calculations inspected, search deferral preserved |
+| P1 | Domain DTOs, strict parameter allowlists, dates, sort aliases, mandatory ordering and ApiError validation implemented |
+| P2 | Forward migrations, persisted historical marker, SQL-import lifecycle trigger and pure database voucher calculations implemented |
+| P3 | Product and wishlist filters/ranking before paging; unavailable wishlist DTO implemented |
+| P4 | Review filters/statistics and variantId; order tabs and filtered counts implemented; followed-shop listing retained |
+| P5 | Cart-context voucher filters, replacement, stacking and exact net savings in PostgreSQL implemented and compared to real checkout |
+| P6 | Focused test gate and measured payment index complete; primary full-suite build and broader existing catalog regressions remain blocked |
+
+## Architecture and API changes
+
+Controllers bind validated domain DTOs separately from Pageable. Services establish parent access/ownership and orchestrate conversion; domain repositories own query construction. ReviewSpecifications and OrderSpecifications supply composable predicates. ProductQueryRepository uses independent correlated source aggregates so variant/review/order joins cannot multiply roots or totals. ReviewQueryRepository owns variant-parent checks and whole-product statistics. VoucherQueryRepository applies candidate evaluation before LIMIT/OFFSET and matching counts. Collections are hydrated for the selected page only; voucher entities/allocations and usage statistics are batch loaded.
+
+The existing page envelope, defaults, owner restrictions and ApiError remain. Added public sort aliases are mapped to fixed query expressions, never interpolated user SQL. Missing price/unrated/publication values sort last as approved. Wishlist adds purchasable and unavailabilityReasons; review cards add variantId. New endpoints:
+
+- GET /api/products/{productId}/reviews/statistics
+- GET /api/me/orders/tab-counts
+
+Cart-aware voucher results add optional cartEvaluation {applicable,savings,currency}; ordinary listings omit it. A contextual result can have zero or signed negative net savings; no clamping is performed. Currency is VND, consistent with existing product monetary contracts. Current checkout discount bases, caps, HALF_UP percentage rounding, per-shop shipping, quota/allocation requirements, retained-selection rejection and slot replacement are preserved. Preview calls never consume allocations, reserve stock, create redemptions or change saved selections. Expiry now excludes the exact end instant consistently in listings, previews and checkout.
+
+See [API guide](pagination.md) for parameters, examples, tabs and response semantics, and [ADR](pagination-filtering-adr.md) for the decision log.
+
+## Migrations and dependencies
+
+| Migration | Change |
+| --- | --- |
+| V11 | Nullable first_published_at, persisted publication_history_unknown marker, lifecycle trigger covering ORM and direct SQL imports/updates. Historical dates are not fabricated; reactivation preserves first publication. |
+| V12 | STABLE read-only voucher_read_total and immutable numeric voucher_read_discount functions; no extensions or external infrastructure |
+| V13 | payments(order_id,id DESC) index for latest-payment status/tab predicates |
+
+No existing migration was edited. No runtime dependency, Querydsl, unaccent, pg_trgm, cache or search engine was added. The standalone formatter was downloaded only into disposable target tooling, not added to the POM.
+
+## Executed verification
+
+Use scripts/verify-filtering.ps1 for the reproducible scoped gate, with -Scope Regression for broader API tests. Like the existing idempotency verifier, it creates a fresh target/filtering-verification/run-* output and an explicit test compilation selection without changing the primary POM or deleting tests. This deliberately distinguishes feature verification from the failing primary build. Prerequisites are JDK 25, cached Maven dependencies (script uses offline mode) and accessible local Docker. PostgreSQL used: 18.7 via postgres:18-alpine.
+
+| Evidence | Result |
+| --- | --- |
+| Direct Maven main compile | Passed |
+| target/filter-feature-complete.log | 89 unit/controller + 41 database/API/checkout/upgrade tests passed; zero failures/errors/skips |
+| target/filter-final.log | Final source verification passed: 89 unit/controller + 41 PostgreSQL/API/checkout/upgrade tests, zero failures/errors/skips |
+| target/filter-regression2.log | Earlier broader selection: 89 unit/controller passed; 64 integration/API tests ran, 61 passed and 3 existing ProductControllerIT detail/variant cases failed; zero errors/skips |
+| target/filter-full-verify.log | Primary mvn verify executed; fails at 15 existing test compilation errors, before running the full suite |
+
+The primary missing-method errors are in seven existing sources: UserPlatformVoucherControllerTest, UserPlatformVoucherServiceIT, UserPlatformVoucherServiceImplTest, MeControllerTest, RoleServiceIT, UserServiceIT and UserServiceImplTest. They reference removed user-voucher detail or getUserRoles methods. These same blockers are documented in the existing idempotency implementation report. They were not masked with production compatibility methods or deleted tests. Two tests referencing the voucher repository's renamed exclusive-expiry query were updated as part of this feature, and VoucherUtilsTest's equality expectation now reflects the explicitly approved expiry change.
+
+Broader catalog failures concern existing getProduct detail behavior (500 for existing/missing records) and the removed variants route (404 where its older test expects 200). This implementation leaves the detail method and route set unchanged. They remain outside this feature's list-query implementation. Full-suite release verification remains incomplete.
+
+New test sources:
+
+- common/validation/FilterContractTest: strict parameters, deferred feature rejection, range/date and sort conflicts.
+- common/controller/FilterControllerTest: binding, validation and service dispatch through real MVC slices.
+- common/controller/FilteringControllerIT: authenticated real product/review/order/wishlist/voucher HTTP contracts, counts, field errors, deep empty pages and owned-voucher savings.
+- common/service/FilteringServiceIT: same-variant semantics, independent aggregates, rating/unrated behavior, calendar dates, ownership, tabs, unavailable wishlist, publication history, voucher SQL/calculator parity, actual multi-shop checkout totals, slot replacement, zero net savings, retained quota errors and preview side-effect checks.
+- common/service/FilteringMigrationRepositoryIT: disposable V10 upgrade, unknown historical rows, first activation and reactivation retention.
+
+Parity exercises percentage/fixed values, fractional monetary bases, caps, minimum spend, shop/platform stacking and actual persisted checkout/payment totals across multiple shops. The numeric matrix also compares database discounts to VoucherDiscountCalculator across zero and fractional bases, values and caps. No performance SLA or production concurrency guarantee is inferred from these tests. The primary POM configures no Checkstyle, PMD, SpotBugs or Spotless gate. Scoped git whitespace checks and documentation-link/migration-text checks were executed; existing unrelated whitespace issues in the wider working tree are not attributed to this feature. The final suite manifest is target/filter-final-manifest.json.
+
+## Performance evidence
+
+The pre-index PostgreSQL EXPLAIN (ANALYZE, BUFFERS) probe used 10,001 payment attempts. A latest-payment lookup scanned 10,000 unrelated rows with 84 shared buffer hits; the proposed composite index changed this to an index-only lookup (4 shared hits and 2 reads). Observed execution was approximately 0.418 ms versus 0.092 ms in that disposable run. This supports V13 but is not a general latency promise. The original measurement and subsequent index verification are retained under target/filtering-verification/target/.
+
+Other query changes preserve root-level paging, EXISTS for collection predicates, independent aggregate subqueries, to-one fetch graphs and bounded collection/DTO hydration. No arbitrary voucher candidate truncation or page-local sorting is used. Voucher evaluation deliberately prioritizes exact checkout parity; very large candidate/cart workloads still need environment-specific profiling before production sizing. No speculative index combinations were introduced.
+
+## Requirement traceability
+
+| Approved IDs | Implementation | Verification |
+| --- | --- | --- |
+| QRY-01, ARCH-01, DATA-01 | Domain Specifications and query repositories, source-table aggregates | FilteringServiceIT; existing PaginationServiceIT |
+| SEM-01/02, PRICE-01 | ProductFilter and ProductQueryRepository; wishlist availability | priceSortIsGlobalAndCountsAreAccurate, priceAndStockMustMatchSameVariant, missingPriceAndUnknownTimestampSortLast; real API product/wishlist tests |
+| SEM-03, RATING-01 | Unrounded minimum-rating predicate, NULLS LAST, review-count tie ordering | ratingUsesUnroundedAverageAndUnratedLast; MVC integer/range validation |
+| SEM-04, PUB-01/02 | Product lifecycle and V11 persisted marker/trigger | publicationHistoryIsNotFabricated; V10 upgrade test |
+| SEM-06 | Vietnam calendar conversion and filter date predicates | dateWindowIsVietnamCalendarDay; reviewPresenceAndVietnamDateBoundaries |
+| ORD-01/02/03, API-04/06 | OrderSpecifications, OrderTab, order list/tab-count routes | paymentTabsUseLatestAttemptAndDistinguishCod, orderCountsKeepOwnershipAndIgnoreSelectedStatus; HTTP tabs/counts and conflict tests |
+| WISH-01, RESP-03 | WishlistProductResponse and owner-scoped hydration | unavailableWishlistRemainsVisible; HTTP unavailable wishlist test |
+| REVIEW-01/02/03, RESP-01/05 | ReviewFilter, review queries, statistics DTO, variantId and field error | review presence/statistics/mismatch tests; review sort policy unit test; real HTTP statistics/variant errors |
+| RESP-02 | Separate owner-filtered tab counts | service counts and real HTTP counts tests |
+| API-01/02/03/05, SORT-01 | FilterParameters, Pageable support, SortPolicy and endpoint alias maps | FilterContractTest, FilterControllerTest, existing PaginationSupportTest and API tests |
+| VOUCH-01/02/05/06/07/08, RESP-04 | VoucherQueryRepository, V12 exact read calculations, optional contextual DTO | SQL numeric matrix; actual multi-shop checkout parity; replacement, zero savings, quota rejection, side-effect and owned/global HTTP tests |
+| VOUCH-03/04 | Exclusive end date in VoucherUtils, list queries and SQL evaluation | expiryIsExclusiveInDatabaseAndJava; updated VoucherUtilsTest and existing voucher list regressions |
+| TEST-01, PERF-01 | Scoped verification helper and V13 measured index | actual executed logs, PostgreSQL plans and migration tests |
+| SEM-05, SEARCH-01/02/03, CAT-01 | Explicitly deferred; no search/category API parameters or extension | strict rejection tests; TODO SEARCH-FUTURE-01/02/03 and FILTER-FUTURE-01 |
+| DOC-01, SCOPE-01 | ADR, guide, phased plan, this report and TODO reconciliation | documentation/link/whitespace inspection; no unrelated refactoring or deployment |
+
+## Limitations, deviations and release criteria
+
+No approved business rule or query technology was replaced. Class names follow existing domain conventions; focused records/maps are used rather than unnecessary generic wrappers. Publication tracking also uses a trigger because SQL imports bypass JPA callbacks. Voucher calculations remain database-side and are compared with checkout; no fallback architecture was needed.
+
+The three broader catalog regressions and primary compilation blockers must be resolved before a full-suite release claim. No production database migration or frontend consumer rollout has been performed. URL state/page reset/clear filters/empty-state UI behavior remains the documented consumer integration checklist; this implementation is backend-only as scoped by the ADR/plan. Search, category filters, cursor paging, relevance/suggestions, summaries/cache and dedicated load-testing remain deferred or outside current scope. Further implementation questions are needed only for concrete blockers that require changing an approved rule.
```
- [docs/pagination.md](#file-005) — API guide hiện tại: parameters, aliases, counts/statistics, unavailable wishlist, cart evaluation và migrations.

<a id="file-005"></a>
## docs/pagination.md

**7. Tài liệu & verification · modified · +58/−10**

API guide hiện tại: parameters, aliases, counts/statistics, unavailable wishlist, cart evaluation và migrations.

```diff
diff --git a/docs/pagination.md b/docs/pagination.md
--- a/docs/pagination.md
+++ b/docs/pagination.md
@@ -1,27 +1,29 @@
 # Pagination and sorting
+
+> Implemented backend contract (2026-11-24). See [the ADR](pagination-filtering-adr.md), [implementation plan](pagination-filtering-implementation-plan.md) and [verification report](pagination-filtering-implementation-report.md). All searching and category filtering remain deferred. Existing name/number sorting remains supported. Full-suite release verification has baseline blockers documented in the report.
 
 The following GET endpoints now return a page object instead of a JSON array.
 Authentication and permissions are unchanged. Clients must read `content`.
 
 | Endpoint | Default order | Allowed sort fields |
 | --- | --- | --- |
-| `/api/products` | `id,desc` | `id`, `productName` |
-| `/api/shops/{shopId}/products` | `id,desc` | `id`, `productName` |
+| `/api/products` | `id,desc` | `id`, `productName`, `price`, `soldCount`, `rating`, `reviewCount`, `firstPublishedAt` |
+| `/api/shops/{shopId}/products` | `id,desc` | `id`, `productName`, `price`, `soldCount`, `rating`, `reviewCount`, `firstPublishedAt` |
 | `/api/products/{productId}/reviews` | `createdAt,desc` | `id`, `createdAt`, `rating` |
 | `/api/me/orders` | `placedAt,desc` | `id`, `placedAt`, `payableTotal`, `orderNumber` |
-| `/api/me/wishlist` | `addedAt,desc` | `id`, `addedAt`, `productName` |
+| `/api/me/wishlist` | `addedAt,desc` | `id`, `addedAt`, `productName`, `price`, `soldCount`, `rating` |
 | `/api/me/followed-shops` | `followedAt,desc` | `id`, `followedAt`, `shopName` |
-| `/api/platform-vouchers` | `id,desc` | `id`, `title`, `validFrom`, `validUntil`, `discountValue` |
-| `/api/shops/{shopId}/vouchers` | `id,desc` | `id`, `title`, `validFrom`, `validUntil`, `discountValue` |
-| `/api/me/platform-vouchers` | `id,desc` | `id`, `title`, `validFrom`, `validUntil`, `quantity` |
+| `/api/platform-vouchers` | `id,desc` | `id`, `title`, `validFrom`, `validUntil`, `discountValue`, `savings` |
+| `/api/shops/{shopId}/vouchers` | `id,desc` | `id`, `title`, `validFrom`, `validUntil`, `discountValue`, `savings` |
+| `/api/me/platform-vouchers` | `id,desc` | `id`, `title`, `validFrom`, `validUntil`, `quantity`, `savings` |
 
 ## Request
 
 Controllers receive Spring Data `Pageable` with `@PageableDefault`. A single
 `PaginationSupport.prepare` call validates the original query parameters, maps
 public fields and normalizes ordering. There is no pagination interceptor,
-custom MVC configuration, custom argument resolver or request DTO.
+custom MVC configuration or custom argument resolver. Domain filter DTOs are bound separately from Pageable and validated before query execution.
 
 The additional `@RequestParam MultiValueMap` is necessary to reject invalid input
 that Spring has already normalized (for example, negative page or oversized size).
 It is used only for validation; Spring still binds the actual Pageable.
@@ -37,14 +39,14 @@
 - Sort fields are case-sensitive aliases; directions are case-insensitive.
 - Whitespace in `sort` is rejected with 400. This stricter syntax was explicitly approved
   during the Spring Data Web refactor; use `sort=productName,desc`.
 - Append root `id ASC` to resolve ties unless explicitly sorted already. Preserve explicit
-  client field order/directions; repeated mapped properties use their first occurrence.
+  client field order/directions except mandatory secondary fields; repeated mapped properties use their first occurrence. Newest adds ID descending by default; savings uses voucher ID ascending.
 - On wishlist/follow/user-voucher endpoints, the public `id` sort refers to the product/shop/voucher
   ID returned in the DTO. Internal membership IDs are used only as unique tie-breakers.
-- Null timestamps follow PostgreSQL ordering: ASC places null last; DESC places null first.
+- Publication timestamps, missing prices and unrated products sort last in both directions. Voucher validUntil sorts place non-expiring vouchers last. Other existing nullable timestamp sorts retain PostgreSQL ordering.
 - Unsupported fields, invalid directions and malformed sort expressions return 400.
-- Computed product price ranges, sold quantities and aggregate ratings are not sort options.
+- Computed sorts run in the database before pagination. Price means minimum qualifying variant price in either direction; rating requires reviewCount DESC; review rating requires createdAt DESC. Conflicting explicit secondary directions return 400. Sales count only quantities in COMPLETED orders.
 - This is offset pagination. Separate requests do not promise an immutable snapshot while data changes.
 
 ## Response
 
@@ -90,4 +92,50 @@
 GET http://localhost:8080/api/products/123/reviews?page=1&size=10&sort=rating,desc
 ```
 
 Read `content` for DTOs and `totalPages`/`last` to decide whether to request another page.
+
+
+## Filter parameters
+
+Unknown parameters, repeated scalar parameters, malformed/empty values, invalid enums/IDs and reversed ranges return 400 using ApiError. Repeated multi-value parameters are deduplicated: OR within a group, AND across groups. Boolean parameters accept exactly true or false. Positive nonexistent filter IDs produce no matches, except the existing parent-resource 404 checks.
+
+| Endpoint family | Filters |
+| --- | --- |
+| Products / wishlist | minPrice, maxPrice (nonnegative), minRating (integer 1–5), inStock |
+| Reviews | repeated rating (1–5), variantId, hasImages, hasComment, createdFrom, createdTo |
+| Orders | repeated status, tab, placedFrom, placedTo, shopId, paymentStatus |
+| Vouchers | availability=active/upcoming, discountType=FIXED_AMOUNT/PERCENTAGE, applicableToCart |
+
+Search parameters keyword/orderNumber/productName and category filters are not accepted. This does not remove the existing productName/orderNumber sort aliases.
+
+Price and inStock=true must match the same validly priced variant; stock is on-hand minus reserved, bounded at zero. inStock=false/omitted adds no stock restriction. Products with no valid price remain when neither filter applies, and sort last by price. minRating compares the unrounded average; unrated products do not match a supplied threshold. hasImages/hasComment=false requires absence; omitted means unrestricted. Whitespace-only comments are absent. An existing variant belonging to a different path product returns 400 with fieldErrors.variantId; a nonexistent variant yields an empty page.
+
+Dates use YYYY-MM-DD and inclusive Vietnam calendar days (Asia/Ho_Chi_Minh); the database interval is [first-day start, day-after-last start). Either boundary may be omitted.
+
+```http
+GET /api/products?minPrice=100000&maxPrice=300000&inStock=true&sort=price,asc
+GET /api/products/123/reviews?rating=1&rating=2&hasImages=true&createdFrom=2026-11-01&createdTo=2026-11-24
+GET /api/me/orders?tab=AWAITING_SHIPMENT&shopId=12
+```
+
+## Statistics, order tabs and wishlist
+
+GET /api/products/{productId}/reviews/statistics returns reviewCount, averageRating, ratingCounts for stars 1–5, reviewsWithImagesCount, and variants [{variantId,reviewCount}]. It enforces product visibility and accepts no list filters. With no reviews, counts and average are zero and variants is empty. Review pages expose variantId and their own filtered totalElements.
+
+Order tab values: ALL, AWAITING_PAYMENT, AWAITING_SHIPMENT, IN_TRANSIT, AWAITING_RECEIPT_CONFIRMATION, COMPLETED. Omitted means ALL. Any explicit tab and status together return 400. Awaiting payment means PENDING with latest payment (highest ID) MOMO and PENDING/FAILED. Awaiting shipment groups PENDING/CONFIRMED/PROCESSING excluding awaiting-payment orders; remaining tabs map to SHIPPED, DELIVERED, COMPLETED respectively. Missing payment records match no explicit paymentStatus.
+
+GET /api/me/orders/tab-counts returns a map keyed by those tab values. It accepts only placedFrom, placedTo, shopId and paymentStatus. Counts enforce ownership and apply those filters independently of selected list status/tab; page/size/sort/status/tab parameters are rejected. Separate list/statistics requests do not promise the same snapshot.
+
+Wishlist cards add purchasable and unavailabilityReasons (OUT_OF_STOCK, PRODUCT_INACTIVE, SHOP_INACTIVE, NO_VALID_PRICE). Entries remain visible to their owner without granting hidden detail access; checkout still validates the chosen variant and quantity. Missing valid prices are represented as null in these wishlist cards. Ordinary catalog/mutation card DTOs retain their contracts.
+
+## Cart-aware voucher queries
+
+Ordinary voucher listings omit cartEvaluation. applicableToCart=true or sort=savings,asc|desc evaluates the authenticated user's selected saved-cart items. Contextual queries require authentication and a nonempty selection; they are read-only. applicableToCart=false/omitted adds no cart restriction unless savings sorting is requested.
+
+Each candidate replaces its own slot; other selections follow checkout rules, including rejection of invalid retained vouchers. Platform vouchers use merchandise after shop discounts; shop vouchers use their shop subtotal and account for the retained platform voucher's effect. Savings is the exact signed difference between empty-slot and candidate final totals, not the voucher's nominal value; zero and negative results are not clamped. Only applicable candidates are returned. Evaluation happens in PostgreSQL before paging and matching counts.
+
+Contextual cards include cartEvaluation={applicable:true,savings:decimal,currency:"VND"}. Savings sorting permits exactly one requested sort expression and uses voucher ID ASC as its tie-breaker. No inventory, allocations, selections or redemptions are modified. Checkout recalculates before purchase. Voucher validity is start-inclusive and end-exclusive everywhere; null expiry has no end restriction.
+
+## Database dependencies
+
+Apply forward migrations V11 (publication timestamp/history marker and lifecycle trigger), V12 (read-only voucher calculations) and V13 (measured latest-payment index). Historical rows retain unknown publication dates. New first ACTIVE publication receives a timestamp; reactivation preserves it, including SQL-import/update paths. No unaccent, pg_trgm, Querydsl or new runtime library is introduced.
```
- [scripts/verify-filtering.ps1](#file-006) — Scoped Maven gate có output riêng mỗi lần; tách Feature/Regression khỏi primary build có baseline blockers.

<a id="file-006"></a>
## scripts/verify-filtering.ps1

**7. Tài liệu & verification · new · +66/−0**

Scoped Maven gate có output riêng mỗi lần; tách Feature/Regression khỏi primary build có baseline blockers.

```diff
diff --git a/scripts/verify-filtering.ps1 b/scripts/verify-filtering.ps1
new file mode 100644
--- /dev/null
+++ b/scripts/verify-filtering.ps1
@@ -0,0 +1,66 @@
+param(
+    [ValidateSet('postgres:17-alpine', 'postgres:18-alpine')]
+    [string]$PostgresImage = 'postgres:18-alpine',
+    [ValidateSet('Feature', 'Regression')]
+    [string]$Scope = 'Feature'
+)
+$ErrorActionPreference = 'Stop'
+$repositoryRoot = (Resolve-Path -LiteralPath (Join-Path $PSScriptRoot '..')).Path
+$verificationDirectory = Join-Path $repositoryRoot 'target/filtering-verification'
+New-Item -ItemType Directory -Path $verificationDirectory -Force | Out-Null
+
+# This is a scoped filtering test project. Primary verify currently has pre-existing missing-method test compilation failures. It does not change pom.xml or delete existing tests,
+# or establish a full-suite pass. Run the primary Maven verify separately; see the report.
+[xml]$verificationPom = Get-Content -LiteralPath (Join-Path $repositoryRoot 'pom.xml') -Raw
+$namespaceUri = 'http://maven.apache.org/POM/4.0.0'
+$namespaces = [System.Xml.XmlNamespaceManager]::new($verificationPom.NameTable)
+$namespaces.AddNamespace('m', $namespaceUri)
+$build = $verificationPom.SelectSingleNode('/m:project/m:build', $namespaces)
+function Add-ValueElement($parent, [string]$name, [string]$value) {
+    $element = $verificationPom.CreateElement($name, $namespaceUri)
+    $element.InnerText = $value
+    [void]$parent.AppendChild($element)
+}
+Add-ValueElement $build 'sourceDirectory' (Join-Path $repositoryRoot 'src/main/java')
+Add-ValueElement $build 'testSourceDirectory' (Join-Path $repositoryRoot 'src/test/java')
+# A fresh output directory prevents old JUnit XML/classes from a broader selection
+# being mistaken for results from this run. Preserve earlier evidence without deletion.
+$runDirectory = Join-Path $verificationDirectory ('run-' + [DateTime]::UtcNow.ToString('yyyyMMddHHmmssfff'))
+Add-ValueElement $build 'directory' $runDirectory
+foreach ($resource in @(@('resources', 'resource', 'src/main/resources'), @('testResources', 'testResource', 'src/test/resources'))) {
+    $group = $verificationPom.CreateElement($resource[0], $namespaceUri)
+    $entry = $verificationPom.CreateElement($resource[1], $namespaceUri)
+    Add-ValueElement $entry 'directory' (Join-Path $repositoryRoot $resource[2])
+    [void]$group.AppendChild($entry)
+    [void]$build.AppendChild($group)
+}
+$config = $verificationPom.SelectSingleNode("//m:execution[m:id='default-testCompile']/m:configuration", $namespaces)
+if ($null -eq $config) { throw 'Expected compiler test execution was not found; inspect the primary POM.' }
+$includes = $verificationPom.CreateElement('testIncludes', $namespaceUri)
+$patterns = @('**/config/*.java', '**/fixture/**/*.java', '**/testdata/**/*.java',
+    '**/common/service/FilteringServiceIT.java', '**/common/service/FilteringMigrationRepositoryIT.java', '**/common/service/PaginationServiceIT.java',
+    '**/common/pagination/*Test.java', '**/common/validation/FilterContractTest.java',
+    '**/common/controller/FilterControllerTest.java', '**/common/controller/FilteringControllerIT.java', '**/promotion/util/*Test.java',
+    '**/order/service/CheckoutServiceIT.java')
+if ($Scope -eq 'Regression') {
+    $patterns += @('**/catalog/controller/ProductControllerIT.java', '**/engagement/controller/ProductReviewControllerIT.java',
+        '**/engagement/controller/WishlistControllerIT.java', '**/promotion/controller/VoucherControllerIT.java',
+        '**/promotion/controller/ShopVoucherControllerIT.java', '**/order/controller/OrderControllerIT.java')
+}
+foreach ($pattern in $patterns) { Add-ValueElement $includes 'testInclude' $pattern }
+[void]$config.AppendChild($includes)
+$pomPath = Join-Path $verificationDirectory 'pom.xml'
+$verificationPom.Save($pomPath)
+$unitTests = 'PaginationSupportTest,FilterContractTest,FilterControllerTest,VoucherUtilsTest,VoucherDiscountCalculatorTest'
+$integrationTests = 'FilteringServiceIT,FilteringMigrationRepositoryIT,FilteringControllerIT,PaginationServiceIT,CheckoutServiceIT'
+if ($Scope -eq 'Regression') {
+    $integrationTests += ',ProductControllerIT,ProductReviewControllerIT,WishlistControllerIT,VoucherControllerIT,ShopVoucherControllerIT,OrderControllerIT'
+}
+Push-Location -LiteralPath $repositoryRoot
+try {
+    & (Join-Path $repositoryRoot 'mvnw.cmd') -o -B -f $pomPath "-Dtest=$unitTests" "-Dit.test=$integrationTests" "-Dtest.postgres.image=$PostgresImage" verify
+    $verificationExitCode = $LASTEXITCODE
+} finally {
+    Pop-Location
+}
+exit $verificationExitCode
```
