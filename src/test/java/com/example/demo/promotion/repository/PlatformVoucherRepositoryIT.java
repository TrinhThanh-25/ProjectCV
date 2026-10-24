package com.example.demo.promotion.repository;

import static com.example.demo.testdata.common.PaginationTestData.pageable;
import static org.assertj.core.api.Assertions.assertThat;

import com.example.demo.config.RepositoryIntegrationSupport;
import com.example.demo.fixture.order.OrderFixtures;
import com.example.demo.fixture.promotion.VoucherFixtures;
import com.example.demo.order.enums.OrderStatus;
import com.example.demo.promotion.entity.PlatformVoucher;
import java.time.Instant;
import java.time.temporal.ChronoUnit;
import java.time.ZoneOffset;
import java.util.List;
import java.util.Map;
import java.util.stream.Collectors;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;

class PlatformVoucherRepositoryIT extends RepositoryIntegrationSupport {

    private OrderFixtures orders;

    private VoucherFixtures vouchers;

    @Autowired
    PlatformVoucherRepository repository;

    @BeforeEach
    void setUpFixtures() {
        orders = new OrderFixtures(entityManager, transactionManager);
        vouchers = new VoucherFixtures(entityManager, transactionManager);
    }

    @Test
    void findByValidUntilIsNullOrValidUntilGreaterThanEqual_shouldIncludeNonExpiringAndFutureVouchersButExcludeExpiredVouchers() {
        Long unlimited = vouchers.platformVoucher(null);
        Long future = vouchers.platformVoucher(10);
        Long expired = vouchers.platformVoucher(10);
        Instant now = Instant.now();
        jdbc.update(
            "UPDATE platform_vouchers SET valid_until=? WHERE id=?",
            now.plus(1, ChronoUnit.DAYS).atOffset(ZoneOffset.UTC),
            future
        );
        jdbc.update(
            "UPDATE platform_vouchers SET valid_until=? WHERE id=?",
            now.minus(1, ChronoUnit.DAYS).atOffset(ZoneOffset.UTC),
            expired
        );
        List<Long> ids = repository
            .findByValidUntilIsNullOrValidUntilGreaterThanEqual(now, pageable())
            .stream()
            .map(PlatformVoucher::getId)
            .toList();

        assertThat(ids.containsAll(List.of(unlimited, future))).isTrue();
        assertThat(ids.contains(expired)).isFalse();
    }

    @Test
    void countRedemptionsByVoucherIds_shouldIncludeZeroUsageForRequestedVouchers() {
        Long used = vouchers.platformVoucher(10);
        Long unused = vouchers.platformVoucher(10);
        OrderFixtures.Purchase purchase = orders.purchase(OrderStatus.PENDING);
        vouchers.platformRedemption(purchase.checkoutId(), used);
        Map<Long, Long> counts = repository
            .countRedemptionsByVoucherIds(List.of(used, unused))
            .stream()
            .collect(
                Collectors.toMap(VoucherUsageCount::getVoucherId, VoucherUsageCount::getUsedCount)
            );

        assertThat(counts).isEqualTo(Map.of(used, 1L, unused, 0L));
    }
}
