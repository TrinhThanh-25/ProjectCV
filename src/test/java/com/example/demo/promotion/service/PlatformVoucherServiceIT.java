package com.example.demo.promotion.service;

import static org.assertj.core.api.Assertions.assertThat;
import static org.junit.jupiter.api.Assertions.*;

import com.example.demo.config.ServiceIntegrationSupport;
import com.example.demo.fixture.order.OrderFixtures;
import com.example.demo.fixture.promotion.VoucherFixtures;
import com.example.demo.order.enums.OrderStatus;
import java.time.LocalDateTime;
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
            LocalDateTime.now().minusDays(1),
            expired
        );

        assertThat(
            service
                .getPlatformVouchers()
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
