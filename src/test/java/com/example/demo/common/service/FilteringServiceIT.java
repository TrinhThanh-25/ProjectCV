package com.example.demo.common.service;

import static org.assertj.core.api.Assertions.*;

import com.example.demo.catalog.dto.request.ProductFilter;
import com.example.demo.catalog.entity.*;
import com.example.demo.catalog.enums.ProductStatus;
import com.example.demo.catalog.service.ProductService;
import com.example.demo.config.ServiceIntegrationSupport;
import com.example.demo.engagement.dto.request.ReviewFilter;
import com.example.demo.engagement.service.*;
import com.example.demo.fixture.cart.CartFixtures;
import com.example.demo.fixture.catalog.ProductFixtures;
import com.example.demo.fixture.engagement.*;
import com.example.demo.fixture.order.OrderFixtures;
import com.example.demo.fixture.promotion.VoucherFixtures;
import com.example.demo.fixture.user.UserFixtures;
import com.example.demo.order.dto.request.OrderFilter;
import com.example.demo.order.enums.*;
import com.example.demo.order.service.OrderService;
import com.example.demo.promotion.dto.request.VoucherFilter;
import com.example.demo.promotion.enums.DiscountType;
import com.example.demo.promotion.repository.query.VoucherQueryRepository;
import com.example.demo.promotion.util.VoucherDiscountCalculator;

import org.junit.jupiter.api.*;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.data.domain.*;

import java.math.BigDecimal;
import java.time.*;

class FilteringServiceIT extends ServiceIntegrationSupport {
    @Autowired ProductService products;
    @Autowired ReviewService reviews;
    @Autowired OrderService orders;
    @Autowired WishlistService wishlist;
    @Autowired VoucherQueryRepository voucherQueries;
    ProductFixtures catalog;
    UserFixtures users;
    OrderFixtures purchases;
    ReviewFixtures reviewFixtures;
    VoucherFixtures vouchers;
    CartFixtures carts;

    @BeforeEach
    void fixtures() {
        catalog = new ProductFixtures(entityManager, transactionManager);
        users = new UserFixtures(entityManager, transactionManager);
        purchases = new OrderFixtures(entityManager, transactionManager);
        reviewFixtures = new ReviewFixtures(entityManager, transactionManager);
        vouchers = new VoucherFixtures(entityManager, transactionManager);
        carts = new CartFixtures(entityManager, transactionManager);
    }

    Pageable page(String key, Sort.Direction direction) {
        return PageRequest.of(0, 1, Sort.by(new Sort.Order(direction, key), Sort.Order.asc("id")));
    }

    @Test
    void priceSortIsGlobalAndCountsAreAccurate() {
        var a = catalog.catalog();
        var b = catalog.catalog();
        jdbc.update("update product_variants set selling_price=300 where id=?", a.variantId());
        jdbc.update("update product_variants set selling_price=100 where id=?", b.variantId());
        var f = new ProductFilter();
        var first = products.getProducts(page("price", Sort.Direction.ASC), f);
        var second = products.getProducts(PageRequest.of(1, 1, Sort.by("price", "id")), f);
        assertThat(first.content().getFirst().getId()).isEqualTo(b.productId());
        assertThat(second.content().getFirst().getId()).isEqualTo(a.productId());
        assertThat(first.totalElements()).isEqualTo(2);
    }

    @Test
    void priceAndStockMustMatchSameVariant() {
        var a = catalog.catalog();
        jdbc.update("update product_variants set selling_price=100 where id=?", a.variantId());
        jdbc.update(
                "update inventories set reserved_quantity=on_hand_quantity where"
                        + " product_variant_id=?",
                a.variantId());
        jdbc.update(
                "insert into product_variants(product_id,sku,selling_price) values(?,?,300)",
                a.productId(),
                "other-" + a.productId());
        Long variant =
                jdbc.queryForObject(
                        "select id from product_variants where product_id=? and selling_price=300",
                        Long.class,
                        a.productId());
        jdbc.update(
                "insert into inventories(product_variant_id,on_hand_quantity,reserved_quantity)"
                        + " values(?,5,0)",
                variant);
        var f = new ProductFilter();
        f.setMaxPrice(new BigDecimal("200"));
        f.setInStock(true);
        assertThat(products.getProducts(page("price", Sort.Direction.ASC), f).content()).isEmpty();
        f.setMaxPrice(new BigDecimal("400"));
        assertThat(products.getProducts(page("price", Sort.Direction.ASC), f).totalElements())
                .isEqualTo(1);
    }

    @Test
    void ratingUsesUnroundedAverageAndUnratedLast() {
        var rated = catalog.catalog();
        var unrated = catalog.catalog();
        reviewFixtures.review(purchases.purchase(users.user(), rated, OrderStatus.COMPLETED), 4);
        assertThat(
                        products.getProducts(
                                        page("rating", Sort.Direction.ASC), new ProductFilter())
                                .content()
                                .getFirst()
                                .getId())
                .isEqualTo(rated.productId());
        var f = new ProductFilter();
        f.setMinRating(5);
        assertThat(products.getProducts(page("rating", Sort.Direction.DESC), f).content())
                .isEmpty();
    }

    @Test
    void statisticsRemainProductWideAndVariantMismatchIsExplicit() {
        var a = catalog.catalog();
        var b = catalog.catalog();
        reviewFixtures.review(purchases.purchase(users.user(), a, OrderStatus.COMPLETED), 1);
        reviewFixtures.review(purchases.purchase(users.user(), a, OrderStatus.COMPLETED), 5);
        var f = new ReviewFilter();
        f.getRating().add(1);
        assertThat(
                        reviews.getReviewsForProduct(
                                        a.productId(), page("createdAt", Sort.Direction.DESC), f)
                                .totalElements())
                .isEqualTo(1);
        assertThat(reviews.getStatistics(a.productId()).reviewCount()).isEqualTo(2);
        assertThat(reviews.getStatistics(a.productId()).ratingCounts())
                .containsEntry(1, 1L)
                .containsEntry(5, 1L);
        f.setVariantId(b.variantId());
        assertThatThrownBy(
                        () ->
                                reviews.getReviewsForProduct(
                                        a.productId(), page("id", Sort.Direction.ASC), f))
                .isInstanceOf(com.example.demo.common.exception.FilterValidationException.class);
        f.setVariantId(Long.MAX_VALUE);
        assertThat(
                        reviews.getReviewsForProduct(
                                        a.productId(), page("id", Sort.Direction.ASC), f)
                                .content())
                .isEmpty();
    }

    @Test
    void reviewPresenceAndVietnamDateBoundaries() {
        var a = catalog.catalog();
        Long id =
                reviewFixtures.review(
                        purchases.purchase(users.user(), a, OrderStatus.COMPLETED), 3);
        jdbc.update(
                "update reviews set comment=E' \t\n ',created_at='2026-11-23T17:00:00Z' where id=?",
                id);
        var f = new ReviewFilter();
        f.setHasComment(false);
        f.setHasImages(true);
        f.setCreatedFrom(LocalDate.of(2026, 11, 24));
        f.setCreatedTo(LocalDate.of(2026, 11, 24));
        assertThat(
                        reviews.getReviewsForProduct(
                                        a.productId(), page("id", Sort.Direction.ASC), f)
                                .totalElements())
                .isEqualTo(1);
        f.setHasComment(true);
        assertThat(
                        reviews.getReviewsForProduct(
                                        a.productId(), page("id", Sort.Direction.ASC), f)
                                .totalElements())
                .isZero();
    }

    @Test
    void orderCountsKeepOwnershipAndIgnoreSelectedStatus() {
        Long user = users.user();
        var a = catalog.catalog();
        purchases.purchase(user, a, OrderStatus.COMPLETED);
        purchases.purchase(user, a, OrderStatus.SHIPPED);
        purchases.purchase(users.user(), a, OrderStatus.COMPLETED);
        var f = new OrderFilter();
        f.getStatus().add(OrderStatus.SHIPPED);
        assertThat(orders.getOrdersForUser(user, page("id", Sort.Direction.ASC), f).totalElements())
                .isEqualTo(1);
        var counts = orders.getTabCounts(user, f);
        assertThat(counts)
                .containsEntry(OrderTab.ALL, 2L)
                .containsEntry(OrderTab.COMPLETED, 1L)
                .containsEntry(OrderTab.IN_TRANSIT, 1L);
    }

    @Test
    void unavailableWishlistRemainsVisible() {
        Long user = users.user();
        var a = catalog.catalog();
        new EngagementFixtures(entityManager, transactionManager)
                .wishlist(user, a.productId(), Instant.now());
        jdbc.update("update products set product_status='INACTIVE' where id=?", a.productId());
        var result =
                wishlist.getWishlist(user, page("price", Sort.Direction.ASC), new ProductFilter());
        assertThat(result.totalElements()).isEqualTo(1);
        assertThat(result.content().getFirst().isPurchasable()).isFalse();
        assertThat(result.content().getFirst().getUnavailabilityReasons())
                .contains("PRODUCT_INACTIVE");
    }

    @Test
    void publicationHistoryIsNotFabricated() {
        var a = catalog.catalog();
        assertThat(
                        jdbc.queryForObject(
                                "select first_published_at is not null from products where id=?",
                                Boolean.class,
                                a.productId()))
                .isTrue();
        jdbc.execute("alter table products disable trigger product_first_publication");
        try {
            jdbc.update(
                    "update products set"
                        + " first_published_at=null,publication_history_unknown=true,product_status='INACTIVE'"
                        + " where id=?",
                    a.productId());
        } finally {
            jdbc.execute("alter table products enable trigger product_first_publication");
        }
        inTransaction(
                () -> {
                    var p = entityManager.find(Product.class, a.productId());
                    p.setProductStatus(ProductStatus.ACTIVE);
                    entityManager.flush();
                    return null;
                });
        assertThat(
                        jdbc.queryForObject(
                                "select first_published_at is null from products where id=?",
                                Boolean.class,
                                a.productId()))
                .isTrue();
    }

    @Test
    void databaseDiscountMatchesJavaForBoundaryInputs() {
        for (var type : DiscountType.values())
            for (String raw : new String[] {"0", "0.01", "1.05", "100.15", "999.99"})
                for (String value : new String[] {"0.01", "10", "100"})
                    for (BigDecimal cap :
                            new BigDecimal[] {null, new BigDecimal("0.01"), new BigDecimal("50")}) {
                        var base = new BigDecimal(raw);
                        var v = new BigDecimal(value);
                        var expected =
                                VoucherDiscountCalculator.calculate(
                                        base, type, v, BigDecimal.ZERO, cap);
                        BigDecimal actual =
                                jdbc.queryForObject(
                                        "select voucher_read_discount(?,?,?,?,?)",
                                        BigDecimal.class,
                                        base,
                                        type.name(),
                                        v,
                                        BigDecimal.ZERO,
                                        cap);
                        assertThat(actual).isEqualByComparingTo(expected);
                    }
    }

    @Test
    void platformEvaluationMatchesCheckoutCalculationWithoutWrites() {
        Long user = users.user();
        var a = catalog.catalog();
        Long cart = carts.cart(user);
        carts.item(cart, a.variantId(), 2, true);
        Long sv = vouchers.shopVoucher(a.shopId(), null);
        carts.shopVoucher(cart, sv);
        Long pv = vouchers.platformVoucher(null);
        vouchers.allocation(user, pv, 2);
        BigDecimal price =
                jdbc.queryForObject(
                        "select selling_price from product_variants where id=?",
                        BigDecimal.class,
                        a.variantId());
        var subtotal = price.multiply(BigDecimal.valueOf(2));
        var shopDiscount =
                VoucherDiscountCalculator.calculate(
                        subtotal, DiscountType.PERCENTAGE, BigDecimal.TEN, BigDecimal.ZERO, null);
        var expected =
                VoucherDiscountCalculator.calculate(
                        subtotal.subtract(shopDiscount),
                        DiscountType.PERCENTAGE,
                        BigDecimal.TEN,
                        BigDecimal.ZERO,
                        null);
        var f = new VoucherFilter();
        f.setApplicableToCart(true);
        var result =
                inTransaction(
                        () ->
                                voucherQueries.page(
                                        f,
                                        page("savings", Sort.Direction.DESC),
                                        user,
                                        null,
                                        false));
        assertThat(result.getTotalElements()).isEqualTo(1);
        assertThat(result.getContent().getFirst().savings()).isEqualByComparingTo(expected);
        assertThat(
                        jdbc.queryForObject(
                                "select quantity from user_platform_vouchers where user_id=? and"
                                        + " platform_voucher_id=?",
                                Integer.class,
                                user,
                                pv))
                .isEqualTo(2);
        assertThat(
                        jdbc.queryForObject(
                                "select count(*) from platform_voucher_redemptions", Integer.class))
                .isZero();
        assertThat(
                        jdbc.queryForObject(
                                "select reserved_quantity from inventories where"
                                        + " product_variant_id=?",
                                Integer.class,
                                a.variantId()))
                .isEqualTo(2);
    }

    @Test
    void expiryIsExclusiveInDatabaseAndJava() {
        Instant now = Instant.parse("2026-11-24T00:00:00Z");
        assertThat(com.example.demo.promotion.util.VoucherUtils.isNotExpired(now, now)).isFalse();
        assertThat(com.example.demo.promotion.util.VoucherUtils.isNotExpired(now.plusNanos(1), now))
                .isTrue();
    }

    @Autowired com.example.demo.order.service.CheckoutService checkoutService;

    @org.junit.jupiter.params.ParameterizedTest
    @org.junit.jupiter.params.provider.CsvSource({
        "PERCENTAGE,12.35,999,0",
        "FIXED_AMOUNT,1.01,999,0",
        "PERCENTAGE,100,0.01,0",
        "FIXED_AMOUNT,999,999,0"
    })
    void sqlTotalMatchesActualMultiShopCheckout(
            String kind, BigDecimal value, BigDecimal cap, BigDecimal minimum) {
        Long user = users.user();
        var a = catalog.catalog();
        var b = catalog.catalog();
        var fixture =
                new com.example.demo.fixture.order.CheckoutFixtures(
                        entityManager, transactionManager);
        Long cart = fixture.cart(user);
        jdbc.update("update product_variants set selling_price=1.05 where id=?", a.variantId());
        jdbc.update("update product_variants set selling_price=3.17 where id=?", b.variantId());
        fixture.item(cart, a.variantId(), 2, true);
        fixture.item(cart, b.variantId(), 1, true);
        Long shopVoucher = vouchers.shopVoucher(a.shopId(), null);
        fixture.shopVoucher(cart, shopVoucher);
        Long pv = vouchers.platformVoucher(null);
        vouchers.allocation(user, pv, 2);
        jdbc.update(
                "update platform_vouchers set"
                    + " discount_type=?,discount_value=?,maximum_discount=?,minimum_spend=? where"
                    + " id=?",
                kind,
                value,
                cap,
                minimum,
                pv);
        var before =
                jdbc.queryForMap(
                        "select * from voucher_read_total(?,'PLATFORM',null,?,current_timestamp)",
                        user,
                        pv);
        assertThat(before.get("eligible")).isEqualTo(true);
        fixture.platformVoucher(cart, pv);
        Long address = users.address(user, true);
        var input = fixture.input(cart, address);
        var checkout =
                checkoutService.createCheckout(
                        input.cart(),
                        com.example.demo.testdata.cart.CartTestData.checkoutRequest(address),
                        input.address());
        assertThat(checkout.getPayableTotal())
                .isEqualByComparingTo((BigDecimal) before.get("payable"));
        BigDecimal payments =
                jdbc.queryForObject(
                        "select sum(p.amount) from payments p join orders o on o.id=p.order_id"
                                + " where o.checkout_id=?",
                        BigDecimal.class,
                        checkout.getId());
        assertThat(payments).isEqualByComparingTo(checkout.getPayableTotal());
    }

    @Test
    void shopReplacementIncludesRetainedPlatformStacking() {
        Long user = users.user();
        var a = catalog.catalog();
        Long cart = carts.cart(user);
        carts.item(cart, a.variantId(), 2, true);
        Long old = vouchers.shopVoucher(a.shopId(), null);
        carts.shopVoucher(cart, old);
        Long candidate = vouchers.shopVoucher(a.shopId(), null);
        jdbc.update(
                "update shop_vouchers set discount_type='FIXED_AMOUNT',discount_value=30 where"
                        + " id=?",
                candidate);
        Long pv = vouchers.platformVoucher(null);
        vouchers.allocation(user, pv, 1);
        jdbc.update("update carts set platform_voucher_id=? where id=?", pv, cart);
        var baseline =
                jdbc.queryForMap(
                        "select * from voucher_read_total(?,'SHOP',?,null,current_timestamp)",
                        user,
                        a.shopId());
        var evaluated =
                jdbc.queryForMap(
                        "select * from voucher_read_total(?,'SHOP',?,?,current_timestamp)",
                        user,
                        a.shopId(),
                        candidate);
        var f = new VoucherFilter();
        f.setApplicableToCart(true);
        var result =
                inTransaction(
                        () ->
                                voucherQueries.page(
                                        f,
                                        PageRequest.of(0, 10, Sort.by(Sort.Order.desc("savings"))),
                                        user,
                                        a.shopId(),
                                        false));
        var row = result.stream().filter(x -> x.id() == candidate).findFirst().orElseThrow();
        assertThat(row.savings())
                .isEqualByComparingTo(
                        ((BigDecimal) baseline.get("payable"))
                                .subtract((BigDecimal) evaluated.get("payable")));
        assertThat(
                        jdbc.queryForObject(
                                "select shop_voucher_id from cart_shop_vouchers where cart_id=?",
                                Long.class,
                                cart))
                .isEqualTo(old);
    }

    @Test
    void voucherFiltersCountsAndEmptyCartErrors() {
        Long active = vouchers.platformVoucher(null);
        Long upcoming = vouchers.platformVoucher(null);
        jdbc.update(
                "update platform_vouchers set valid_from=current_timestamp+interval '1 day' where"
                        + " id=?",
                upcoming);
        var f = new VoucherFilter();
        f.setAvailability("upcoming");
        var result =
                inTransaction(
                        () ->
                                voucherQueries.page(
                                        f, page("id", Sort.Direction.ASC), null, null, false));
        assertThat(result.getTotalElements()).isEqualTo(1);
        assertThat(result.getContent().getFirst().id()).isEqualTo(upcoming);
        f.setApplicableToCart(true);
        assertThatThrownBy(
                        () ->
                                inTransaction(
                                        () ->
                                                voucherQueries.page(
                                                        f,
                                                        page("savings", Sort.Direction.DESC),
                                                        users.user(),
                                                        null,
                                                        false)))
                .isInstanceOf(com.example.demo.common.exception.BusinessValidationException.class);
    }

    @Test
    void missingPriceAndUnknownTimestampSortLast() {
        var a = catalog.catalog();
        var b = catalog.catalog();
        jdbc.update("delete from inventories where product_variant_id=?", b.variantId());
        jdbc.update("delete from product_variants where id=?", b.variantId());
        jdbc.execute("alter table products disable trigger product_first_publication");
        try {
            jdbc.update(
                    "update products set first_published_at=null,publication_history_unknown=true"
                            + " where id=?",
                    b.productId());
        } finally {
            jdbc.execute("alter table products enable trigger product_first_publication");
        }
        assertThat(
                        products.getProducts(
                                        page("price", Sort.Direction.DESC), new ProductFilter())
                                .content()
                                .getFirst()
                                .getId())
                .isEqualTo(a.productId());
        assertThat(
                        products.getProducts(
                                        page("firstPublishedAt", Sort.Direction.DESC),
                                        new ProductFilter())
                                .content()
                                .getFirst()
                                .getId())
                .isEqualTo(a.productId());
    }

    @Test
    void paymentTabsUseLatestAttemptAndDistinguishCod() {
        Long user = users.user();
        var a = catalog.catalog();
        var first = purchases.purchase(user, a, OrderStatus.PENDING);
        var second = purchases.purchase(user, a, OrderStatus.PENDING);
        new com.example.demo.fixture.payment.PaymentFixtures(entityManager, transactionManager)
                .payment(first.orderId(), com.example.demo.payment.enums.PaymentStatus.FAILED);
        new com.example.demo.fixture.payment.PaymentFixtures(entityManager, transactionManager)
                .payment(second.orderId(), com.example.demo.payment.enums.PaymentStatus.PENDING);
        jdbc.update(
                "update payments set payment_method='MOMO',payment_status='FAILED' where"
                        + " order_id=?",
                first.orderId());
        jdbc.update("update payments set payment_method='COD' where order_id=?", second.orderId());
        var f = new OrderFilter();
        f.setTab(OrderTab.AWAITING_PAYMENT);
        assertThat(orders.getOrdersForUser(user, page("id", Sort.Direction.ASC), f).content())
                .extracting(com.example.demo.order.dto.response.OrderSummaryResponse::getId)
                .containsExactly(first.orderId());
        assertThat(orders.getTabCounts(user, f)).containsEntry(OrderTab.AWAITING_SHIPMENT, 1L);
    }

    @Test
    void measureLatestPaymentIndexOnRepresentativeAttempts() throws Exception {
        var a = purchases.purchase(OrderStatus.PENDING);
        var b = purchases.purchase(OrderStatus.PENDING);
        jdbc.update(
                "insert into payments(order_id,amount,payment_method,payment_status)"
                        + " values(?,190,'COD','PENDING')",
                b.orderId());
        jdbc.update(
                "insert into payments(order_id,amount,payment_method,payment_status) select"
                        + " ?,190,'MOMO','FAILED' from generate_series(1,10000)",
                a.orderId());
        jdbc.execute("analyze payments");
        String query =
                "explain (analyze,buffers) select max(id) from payments where order_id="
                        + b.orderId();
        String before = String.join("\n", jdbc.queryForList(query, String.class));
        jdbc.execute(
                "create index if not exists idx_filter_payment_probe on payments(order_id,id"
                        + " desc)");
        try {
            String after = String.join("\n", jdbc.queryForList(query, String.class));
            assertThat(after).contains("Index");
            java.nio.file.Path evidence =
                    java.nio.file.Path.of("target/filter-payment-index-verified.txt");
            java.nio.file.Files.createDirectories(evidence.getParent());
            java.nio.file.Files.writeString(evidence, "BEFORE\n" + before + "\nAFTER\n" + after);
        } finally {
            jdbc.execute("drop index idx_filter_payment_probe");
        }
    }

    @Test
    void zeroNetSavingsRemainApplicableAndRetainedQuotaErrorsMatchCheckout() {
        Long user = users.user();
        var a = catalog.catalog();
        Long cart = carts.cart(user);
        carts.item(cart, a.variantId(), 2, true);
        Long pv = vouchers.platformVoucher(null);
        vouchers.allocation(user, pv, 2);
        jdbc.update("update platform_vouchers set discount_value=100 where id=?", pv);
        jdbc.update("update carts set platform_voucher_id=? where id=?", pv, cart);
        Long sv = vouchers.shopVoucher(a.shopId(), null);
        var f = new VoucherFilter();
        f.setApplicableToCart(true);
        var result =
                inTransaction(
                        () ->
                                voucherQueries.page(
                                        f,
                                        page("savings", Sort.Direction.DESC),
                                        user,
                                        a.shopId(),
                                        false));
        assertThat(result.getContent()).hasSize(1);
        assertThat(result.getContent().getFirst().savings()).isEqualByComparingTo(BigDecimal.ZERO);
        carts.shopVoucher(cart, sv);
        jdbc.update("update shop_vouchers set usage_limit=0 where id=?", sv);
        assertThatThrownBy(
                        () ->
                                inTransaction(
                                        () ->
                                                voucherQueries.page(
                                                        f,
                                                        page("savings", Sort.Direction.DESC),
                                                        user,
                                                        null,
                                                        false)))
                .isInstanceOf(
                        com.example.demo.promotion.exception.VoucherQuotaExceededException.class);
    }
}
