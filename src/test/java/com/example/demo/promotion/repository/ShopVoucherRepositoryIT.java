package com.example.demo.promotion.repository;

import static com.example.demo.testdata.common.PaginationTestData.pageable;
import static org.assertj.core.api.Assertions.assertThat;

import com.example.demo.config.RepositoryIntegrationSupport;
import com.example.demo.fixture.catalog.ProductFixtures;
import com.example.demo.fixture.order.OrderFixtures;
import com.example.demo.fixture.promotion.VoucherFixtures;
import com.example.demo.order.enums.OrderStatus;
import com.example.demo.promotion.entity.ShopVoucher;
import com.example.demo.shop.enums.ShopStatus;
import java.time.Instant;
import java.util.List;
import java.util.Map;
import java.util.stream.Collectors;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;

class ShopVoucherRepositoryIT extends RepositoryIntegrationSupport {

    private ProductFixtures products;

    private OrderFixtures orders;

    private VoucherFixtures vouchers;

    @Autowired
    ShopVoucherRepository repository;

    @BeforeEach
    void setUpFixtures() {
        products = new ProductFixtures(entityManager, transactionManager);
        orders = new OrderFixtures(entityManager, transactionManager);
        vouchers = new VoucherFixtures(entityManager, transactionManager);
    }

    @Test
    void findRetrievableByShopId_shouldReturnActiveShopVouchers() {
        ProductFixtures.Catalog catalog = products.catalog();
        Long voucher = vouchers.shopVoucher(catalog.shopId(), null);

        assertThat(
            repository
                .findRetrievableByShopId(catalog.shopId(), ShopStatus.ACTIVE, Instant.now(), pageable())
                .stream()
                .map(ShopVoucher::getId)
                .toList()
        ).isEqualTo(List.of(voucher));
    }

    @Test
    void findRetrievableByShopId_shouldExcludeClosedShopVouchers() {
        ProductFixtures.Catalog catalog = products.catalog();
        Long voucher = vouchers.shopVoucher(catalog.shopId(), null);
        jdbc.update("UPDATE shops SET shop_status='CLOSED' WHERE id=?", catalog.shopId());

        assertThat(
            repository.findRetrievableByShopId(catalog.shopId(), ShopStatus.ACTIVE, Instant.now(), pageable()).isEmpty()
        ).isTrue();
    }

    @Test
    void findByIdAndShopIdAndShopShopStatus_shouldExcludeDifferentShop() {
        ProductFixtures.Catalog catalog = products.catalog();
        Long voucher = vouchers.shopVoucher(catalog.shopId(), null);

        assertThat(
            repository.findByIdAndShopIdAndShopShopStatus(voucher, -1L, ShopStatus.ACTIVE).isEmpty()
        ).isTrue();
    }

    @Test
    void findByIdAndShopIdAndShopShopStatus_shouldReturnMatchingShopVoucher() {
        ProductFixtures.Catalog catalog = products.catalog();
        Long voucher = vouchers.shopVoucher(catalog.shopId(), null);

        assertThat(
            repository
                .findByIdAndShopIdAndShopShopStatus(voucher, catalog.shopId(), ShopStatus.ACTIVE)
                .isPresent()
        ).isTrue();
    }

    @Test
    void countRedemptionsByVoucherIds_shouldIncludeVouchersWithNoRedemptions() {
        OrderFixtures.Purchase purchase = orders.purchase(OrderStatus.PENDING);
        Long used = vouchers.shopVoucher(purchase.catalog().shopId(), 10);
        Long unused = vouchers.shopVoucher(purchase.catalog().shopId(), null);
        vouchers.shopRedemption(purchase.orderId(), used);
        Map<Long, Long> counts = repository
            .countRedemptionsByVoucherIds(List.of(used, unused))
            .stream()
            .collect(
                Collectors.toMap(VoucherUsageCount::getVoucherId, VoucherUsageCount::getUsedCount)
            );

        assertThat(counts).isEqualTo(Map.of(used, 1L, unused, 0L));
    }
}
