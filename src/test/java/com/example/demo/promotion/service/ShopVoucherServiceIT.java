package com.example.demo.promotion.service;

import static com.example.demo.testdata.common.PaginationTestData.pageable;
import static org.assertj.core.api.Assertions.assertThat;
import static org.junit.jupiter.api.Assertions.assertThrows;

import com.example.demo.common.exception.ResourceNotFoundException;
import com.example.demo.config.ServiceIntegrationSupport;
import com.example.demo.fixture.order.OrderFixtures;
import com.example.demo.fixture.promotion.VoucherFixtures;
import com.example.demo.order.enums.OrderStatus;
import com.example.demo.promotion.dto.response.ShopVoucherDetailResponse;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;

class ShopVoucherServiceIT extends ServiceIntegrationSupport {

    private OrderFixtures orders;

    private VoucherFixtures vouchers;

    @Autowired
    ShopVoucherService service;

    @BeforeEach
    void setUpFixtures() {
        orders = new OrderFixtures(entityManager, transactionManager);
        vouchers = new VoucherFixtures(entityManager, transactionManager);
    }

    @Test
    void getShopVouchers_shouldIncludeLimitedAndUnlimitedVouchers() {
        OrderFixtures.Purchase purchase = orders.purchase(OrderStatus.PENDING);
        Long limited = vouchers.shopVoucher(purchase.catalog().shopId(), 2);
        Long unlimited = vouchers.shopVoucher(purchase.catalog().shopId(), null);
        vouchers.shopRedemption(purchase.orderId(), limited);

        assertThat(service.getShopVouchers(purchase.catalog().shopId(), pageable()).content()).hasSize(2);
    }

    @Test
    void getShopVoucher_shouldIncludeRemainingQuotaAndAvailability() {
        OrderFixtures.Purchase purchase = orders.purchase(OrderStatus.PENDING);
        Long limited = vouchers.shopVoucher(purchase.catalog().shopId(), 2);
        Long unlimited = vouchers.shopVoucher(purchase.catalog().shopId(), null);
        vouchers.shopRedemption(purchase.orderId(), limited);
        ShopVoucherDetailResponse detail = service.getShopVoucher(
            purchase.catalog().shopId(),
            limited
        );

        assertThat(detail.getRemainingUsage()).isEqualTo(1);
        assertThat(detail.getAvailable()).isTrue();
    }

    @Test
    void getShopVoucher_shouldReportUnlimitedUsage() {
        OrderFixtures.Purchase purchase = orders.purchase(OrderStatus.PENDING);
        Long limited = vouchers.shopVoucher(purchase.catalog().shopId(), 2);
        Long unlimited = vouchers.shopVoucher(purchase.catalog().shopId(), null);
        vouchers.shopRedemption(purchase.orderId(), limited);

        assertThat(
            service.getShopVoucher(purchase.catalog().shopId(), unlimited).getRemainingUsage()
        ).isNull();
    }

    @Test
    void getShopVoucher_shouldRejectDifferentShop() {
        OrderFixtures.Purchase purchase = orders.purchase(OrderStatus.PENDING);
        Long limited = vouchers.shopVoucher(purchase.catalog().shopId(), 2);
        Long unlimited = vouchers.shopVoucher(purchase.catalog().shopId(), null);
        vouchers.shopRedemption(purchase.orderId(), limited);

        assertThrows(ResourceNotFoundException.class, () -> service.getShopVoucher(-1L, limited));
    }
}
