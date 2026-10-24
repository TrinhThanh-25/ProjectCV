package com.example.demo.promotion.service;

import static com.example.demo.testdata.common.PaginationTestData.pageable;
import static org.assertj.core.api.Assertions.assertThat;

import com.example.demo.config.ServiceIntegrationSupport;
import com.example.demo.fixture.order.OrderFixtures;
import com.example.demo.fixture.promotion.VoucherFixtures;
import com.example.demo.order.enums.OrderStatus;
import java.time.Instant;
import java.time.temporal.ChronoUnit;
import java.time.ZoneOffset;
import java.util.List;
import java.util.Map;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;

class PlatformVoucherServiceIT extends ServiceIntegrationSupport {

    private OrderFixtures orders;

    private VoucherFixtures vouchers;

    @Autowired
    PlatformVoucherService service;

    @BeforeEach
    void setUpFixtures() {
        orders = new OrderFixtures(entityManager, transactionManager);
        vouchers = new VoucherFixtures(entityManager, transactionManager);
    }

    @Test
    void getPlatformVouchers_shouldExcludeExpiredVoucher() {
        Long expired = vouchers.platformVoucher(null);
        jdbc.update(
            "UPDATE platform_vouchers SET valid_until=? WHERE id=?",
            Instant.now().minus(1, ChronoUnit.DAYS).atOffset(ZoneOffset.UTC),
            expired
        );

        assertThat(
            service
                .getPlatformVouchers(pageable()).content()
                .stream()
                .noneMatch(v -> v.getId().equals(expired))
        ).isTrue();
    }

    @Test
    void getPlatformVoucher_shouldReportAvailableQuota() {
        Long voucher = vouchers.platformVoucher(1);
        OrderFixtures.Purchase purchase = orders.purchase(OrderStatus.PENDING);

        assertThat(service.getPlatformVoucher(voucher).getAvailable()).isTrue();
    }

    @Test
    void getPlatformVoucher_shouldReportExhaustedQuota() {
        Long voucher = vouchers.platformVoucher(1);
        OrderFixtures.Purchase purchase = orders.purchase(OrderStatus.PENDING);
        vouchers.platformRedemption(purchase.checkoutId(), voucher);

        assertThat(service.getPlatformVoucher(voucher).getAvailable()).isFalse();
    }

    @Test
    void getRedemptionCounts_shouldReturnPersistedUsage() {
        Long voucher = vouchers.platformVoucher(1);
        OrderFixtures.Purchase purchase = orders.purchase(OrderStatus.PENDING);
        vouchers.platformRedemption(purchase.checkoutId(), voucher);

        assertThat(service.getRedemptionCounts(List.of(voucher))).isEqualTo(Map.of(voucher, 1L));
    }
}
