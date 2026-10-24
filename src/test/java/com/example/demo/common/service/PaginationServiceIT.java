package com.example.demo.common.service;

import static org.assertj.core.api.Assertions.assertThat;

import com.example.demo.catalog.dto.response.ProductCardResponse;
import com.example.demo.catalog.service.ProductService;
import com.example.demo.common.response.PageResponse;
import com.example.demo.config.ServiceIntegrationSupport;
import com.example.demo.engagement.dto.response.ReviewResponse;
import com.example.demo.engagement.service.ReviewService;
import com.example.demo.engagement.service.UserShopFollowService;
import com.example.demo.engagement.service.WishlistService;
import com.example.demo.fixture.catalog.ProductFixtures;
import com.example.demo.fixture.engagement.EngagementFixtures;
import com.example.demo.fixture.engagement.ReviewFixtures;
import com.example.demo.fixture.order.OrderFixtures;
import com.example.demo.fixture.promotion.VoucherFixtures;
import com.example.demo.fixture.user.UserFixtures;
import com.example.demo.order.dto.response.OrderSummaryResponse;
import com.example.demo.order.enums.OrderStatus;
import com.example.demo.order.service.OrderService;
import com.example.demo.promotion.dto.response.PlatformVoucherSummaryResponse;
import com.example.demo.promotion.dto.response.ShopVoucherSummaryResponse;
import com.example.demo.promotion.service.PlatformVoucherService;
import com.example.demo.promotion.service.ShopVoucherService;
import com.example.demo.promotion.service.UserPlatformVoucherService;
import com.example.demo.shop.dto.response.ShopSummaryResponse;
import java.time.Instant;
import java.time.ZoneOffset;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Sort;

class PaginationServiceIT extends ServiceIntegrationSupport {

    @Autowired
    ProductService productService;

    @Autowired
    ReviewService reviewService;

    @Autowired
    OrderService orderService;

    @Autowired
    WishlistService wishlistService;

    @Autowired
    UserShopFollowService userShopFollowService;

    @Autowired
    PlatformVoucherService platformVoucherService;

    @Autowired
    ShopVoucherService shopVoucherService;

    @Autowired
    UserPlatformVoucherService userPlatformVoucherService;

    private ProductFixtures products;
    private UserFixtures users;
    private OrderFixtures orders;
    private ReviewFixtures reviews;
    private EngagementFixtures engagement;
    private VoucherFixtures vouchers;

    @BeforeEach
    void setUpFixtures() {
        products = new ProductFixtures(entityManager, transactionManager);
        users = new UserFixtures(entityManager, transactionManager);
        orders = new OrderFixtures(entityManager, transactionManager);
        reviews = new ReviewFixtures(entityManager, transactionManager);
        engagement = new EngagementFixtures(entityManager, transactionManager);
        vouchers = new VoucherFixtures(entityManager, transactionManager);
    }

    @Test
    void getProducts_shouldReturnDisjointStablePagesWithImagesAndAccurateTotals() {
        ProductFixtures.Catalog first = products.catalog();
        ProductFixtures.Catalog second = products.catalog();
        ProductFixtures.Catalog hidden = products.catalog();
        jdbc.update("UPDATE products SET product_status='INACTIVE' WHERE id=?", hidden.productId());
        Sort sort = Sort.by(Sort.Direction.ASC, "productName", "id");

        PageResponse<ProductCardResponse> firstPage = productService.getProducts(PageRequest.of(0, 1, sort));
        PageResponse<ProductCardResponse> secondPage = productService.getProducts(PageRequest.of(1, 1, sort));
        PageResponse<ProductCardResponse> beyond = productService.getProducts(PageRequest.of(4, 1, sort));

        assertThat(firstPage.content()).extracting(ProductCardResponse::getId).containsExactly(first.productId());
        assertThat(secondPage.content()).extracting(ProductCardResponse::getId).containsExactly(second.productId());
        assertPrimaryImage(firstPage.content().getFirst(), first.productId());
        assertThat(firstPage.totalElements()).isEqualTo(2);
        assertThat(firstPage.totalPages()).isEqualTo(2);
        assertThat(firstPage.first()).isTrue();
        assertThat(firstPage.last()).isFalse();
        assertThat(secondPage.last()).isTrue();
        assertThat(beyond.content()).isEmpty();
        assertThat(beyond.totalElements()).isEqualTo(2);
        assertThat(beyond.page()).isEqualTo(4);
    }

    @Test
    void getProductsForShop_shouldCountOnlyProductsBelongingToRequestedShop() {
        ProductFixtures.Catalog requested = products.catalog();
        products.catalog();

        PageResponse<ProductCardResponse> result = productService.getProductsForShop(
            requested.shopId(), PageRequest.of(0, 1, Sort.by("id"))
        );

        assertThat(result.content()).extracting(ProductCardResponse::getId).containsExactly(requested.productId());
        assertThat(result.totalElements()).isEqualTo(1);
        assertPrimaryImage(result.content().getFirst(), requested.productId());
    }

    @Test
    void getReviewsForProduct_shouldResolveTimestampTiesAndFetchOnlyRequestedPageImages() {
        ProductFixtures.Catalog catalog = products.catalog();
        Long first = reviews.review(orders.purchase(users.user(), catalog, OrderStatus.COMPLETED), 4);
        Long second = reviews.review(orders.purchase(users.user(), catalog, OrderStatus.COMPLETED), 5);
        jdbc.update("UPDATE reviews SET created_at=? WHERE id IN (?,?)",
            Instant.parse("2020-01-01T00:00:00Z").atOffset(ZoneOffset.UTC), first, second);

        PageResponse<ReviewResponse> result = reviewService.getReviewsForProduct(
            catalog.productId(), PageRequest.of(0, 1, Sort.by(Sort.Direction.DESC, "createdAt", "id"))
        );

        assertThat(result.content()).extracting(ReviewResponse::getId).containsExactly(second);
        assertThat(result.totalElements()).isEqualTo(2);
        assertThat(result.content().getFirst().getImageIds()).hasSize(1);
        assertThat(result.content().getFirst().getAuthor()).isNotNull();
    }

    @Test
    void getOrdersForUser_shouldPageOwnedOrdersAndIncludeTheirItems() {
        Long user = users.user();
        ProductFixtures.Catalog catalog = products.catalog();
        OrderFixtures.Purchase first = orders.purchase(user, catalog, OrderStatus.PENDING);
        orders.purchase(user, catalog, OrderStatus.PENDING);
        orders.purchase(OrderStatus.PENDING);

        PageResponse<OrderSummaryResponse> result = orderService.getOrdersForUser(
            user, PageRequest.of(1, 1, Sort.by(Sort.Direction.DESC, "id"))
        );

        assertThat(result.content()).extracting(OrderSummaryResponse::getId).containsExactly(first.orderId());
        assertThat(result.totalElements()).isEqualTo(2);
        assertThat(result.content().getFirst().getItems()).hasSize(1);
        assertThat(result.content().getFirst().getShop().getId()).isEqualTo(catalog.shopId());
    }

    @Test
    void getWishlist_shouldPageOwnedMembershipsAndPreserveProductImages() {
        Long user = users.user();
        ProductFixtures.Catalog first = products.catalog();
        ProductFixtures.Catalog second = products.catalog();
        Instant time = Instant.parse("2020-01-01T00:00:00Z");
        engagement.wishlist(user, first.productId(), time);
        engagement.wishlist(user, second.productId(), time);
        engagement.wishlist(users.user(), first.productId(), time);

        PageResponse<ProductCardResponse> result = wishlistService.getWishlist(
            user, PageRequest.of(0, 1, Sort.by(Sort.Direction.DESC, "addedAt", "id"))
        );

        assertThat(result.content()).extracting(ProductCardResponse::getId).containsExactly(second.productId());
        assertThat(result.totalElements()).isEqualTo(2);
        assertPrimaryImage(result.content().getFirst(), second.productId());
    }

    @Test
    void getFollowedShops_shouldFilterClosedShopsBeforeCountingAndPaging() {
        Long user = users.user();
        ProductFixtures.Catalog closed = products.catalog();
        ProductFixtures.Catalog active = products.catalog();
        Instant time = Instant.parse("2020-01-01T00:00:00Z");
        engagement.follow(user, closed.shopId(), time);
        engagement.follow(user, active.shopId(), time);
        jdbc.update("UPDATE shops SET shop_status='CLOSED' WHERE id=?", closed.shopId());

        PageResponse<ShopSummaryResponse> result = userShopFollowService.getFollowedShops(
            user, PageRequest.of(0, 1, Sort.by("id"))
        );

        assertThat(result.content()).extracting(ShopSummaryResponse::getId).containsExactly(active.shopId());
        assertThat(result.totalElements()).isEqualTo(1);
    }

    @Test
    void getPlatformVouchers_shouldExcludeExpiredBeforePagingAndKeepQuotaExhaustedVisible() {
        Long expired = vouchers.platformVoucher(null);
        Long active = vouchers.platformVoucher(null);
        Long exhausted = vouchers.platformVoucher(0);
        jdbc.update("UPDATE platform_vouchers SET valid_until=? WHERE id=?",
            Instant.parse("2000-01-01T00:00:00Z").atOffset(ZoneOffset.UTC), expired);

        PageResponse<PlatformVoucherSummaryResponse> first = platformVoucherService.getPlatformVouchers(
            PageRequest.of(0, 1, Sort.by("id"))
        );
        PageResponse<PlatformVoucherSummaryResponse> second = platformVoucherService.getPlatformVouchers(
            PageRequest.of(1, 1, Sort.by("id"))
        );

        assertThat(first.content()).extracting(PlatformVoucherSummaryResponse::getId).containsExactly(active);
        assertThat(first.totalElements()).isEqualTo(2);
        assertThat(second.content()).extracting(PlatformVoucherSummaryResponse::getId).containsExactly(exhausted);
        assertThat(second.content().getFirst().getAvailable()).isFalse();
    }

    @Test
    void getShopVouchers_shouldFilterExpiryAndZeroLimitBeforePagingAndKeepUnlimitedUsage() {
        ProductFixtures.Catalog catalog = products.catalog();
        Long expired = vouchers.shopVoucher(catalog.shopId(), null);
        vouchers.shopVoucher(catalog.shopId(), 0);
        Long limited = vouchers.shopVoucher(catalog.shopId(), 2);
        Long unlimited = vouchers.shopVoucher(catalog.shopId(), null);
        vouchers.shopVoucher(products.catalog().shopId(), null);
        jdbc.update("UPDATE shop_vouchers SET valid_until=? WHERE id=?",
            Instant.parse("2000-01-01T00:00:00Z").atOffset(ZoneOffset.UTC), expired);

        PageResponse<ShopVoucherSummaryResponse> first = shopVoucherService.getShopVouchers(
            catalog.shopId(), PageRequest.of(0, 1, Sort.by("id"))
        );
        PageResponse<ShopVoucherSummaryResponse> second = shopVoucherService.getShopVouchers(
            catalog.shopId(), PageRequest.of(1, 1, Sort.by("id"))
        );

        assertThat(first.content()).extracting(ShopVoucherSummaryResponse::getId).containsExactly(limited);
        assertThat(first.totalElements()).isEqualTo(2);
        assertThat(second.content()).extracting(ShopVoucherSummaryResponse::getId).containsExactly(unlimited);
        assertThat(second.content().getFirst().getAvailable()).isTrue();
    }

    @Test
    void getPlatformVouchersForUser_shouldFilterOwnershipQuantityAndExpiryBeforePaging() {
        Long user = users.user();
        Long expired = vouchers.platformVoucher(null);
        Long depleted = vouchers.platformVoucher(null);
        Long active = vouchers.platformVoucher(null);
        Long second = vouchers.platformVoucher(null);
        vouchers.allocation(user, expired, 3);
        vouchers.allocation(user, depleted, 0);
        vouchers.allocation(user, active, 2);
        vouchers.allocation(user, second, 1);
        vouchers.allocation(users.user(), active, 3);
        jdbc.update("UPDATE platform_vouchers SET valid_until=? WHERE id=?",
            Instant.parse("2000-01-01T00:00:00Z").atOffset(ZoneOffset.UTC), expired);

        PageResponse<PlatformVoucherSummaryResponse> result = userPlatformVoucherService.getPlatformVouchers(
            user, PageRequest.of(0, 1, Sort.by("platformVoucher.title").and(Sort.by("id")))
        );

        assertThat(result.content()).extracting(PlatformVoucherSummaryResponse::getId).containsExactly(active);
        assertThat(result.totalElements()).isEqualTo(2);
        assertThat(result.content().getFirst().getQuantity()).isEqualTo(2);
    }

    private void assertPrimaryImage(ProductCardResponse response, Long productId) {
        Long imageId = jdbc.queryForObject(
            "SELECT image_upload_id FROM product_images WHERE product_id=? ORDER BY display_order LIMIT 1",
            Long.class, productId
        );
        assertThat(response.getPrimaryImageId()).isEqualTo(imageId);
    }
}
