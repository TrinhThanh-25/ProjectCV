package com.example.demo.promotion.converter;

import static com.example.demo.testdata.common.TimeTestData.FUTURE;
import static com.example.demo.testdata.common.TimeTestData.PAST;
import static com.example.demo.testdata.promotion.VoucherTestData.activeShopVoucher;
import static com.example.demo.testdata.promotion.VoucherTestData.expiredShopVoucher;
import static com.example.demo.testdata.promotion.VoucherTestData.shopVoucher;
import static com.example.demo.testdata.promotion.VoucherTestData.upcomingShopVoucher;
import static org.assertj.core.api.Assertions.assertThat;

import com.example.demo.promotion.dto.response.ShopVoucherDetailResponse;
import com.example.demo.promotion.dto.response.ShopVoucherSummaryResponse;
import com.example.demo.promotion.entity.ShopVoucher;
import com.example.demo.promotion.enums.DiscountType;
import java.math.BigDecimal;
import java.time.Duration;
import java.time.LocalDateTime;
import java.util.List;
import java.util.Map;
import java.util.stream.Stream;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.Arguments;
import org.junit.jupiter.params.provider.CsvSource;
import org.junit.jupiter.params.provider.MethodSource;

class ShopVoucherConverterTest {

    private final ShopVoucherConverter converter = new ShopVoucherConverter();

    @Test
    void toSummaryResponse_shouldMapAllSummaryFieldsAndRemainingTime() {
        ShopVoucher voucher = activeShopVoucher();
        LocalDateTime before = LocalDateTime.now();

        ShopVoucherSummaryResponse result = converter.toSummaryResponse(voucher, 3L);

        LocalDateTime after = LocalDateTime.now();

        assertThat(result)
            .usingRecursiveComparison()
            .ignoringFields("remainingSeconds")
            .isEqualTo(
                ShopVoucherSummaryResponse.builder()
                    .id(8L)
                    .title("Shop discount")
                    .validFrom(PAST)
                    .validUntil(FUTURE)
                    .available(true)
                    .build()
            );
        assertThat(result.getRemainingSeconds()).isBetween(
            Duration.between(after, FUTURE).getSeconds(),
            Duration.between(before, FUTURE).getSeconds()
        );
    }

    @ParameterizedTest(name = "limit={0}, used={1}, available={2}")
    @CsvSource(
        value = {
            "10,0,true",
            "10,9,true",
            "10,10,false",
            "10,11,false",
            "0,0,false",
            "NULL,100,true",
        },
        nullValues = "NULL"
    )
    void toSummaryResponse_shouldReflectQuota(Integer limit, long used, boolean available) {
        ShopVoucher voucher = shopVoucher();
        voucher.setUsageLimit(limit);

        ShopVoucherSummaryResponse summary = converter.toSummaryResponse(voucher, used);

        assertThat(summary.getAvailable()).isEqualTo(available);
        assertThat(summary.getRemainingSeconds()).isNull();
    }

    @ParameterizedTest(name = "{0}")
    @MethodSource("inactiveVouchers")
    void toSummaryResponse_shouldRejectInactivePeriod(String description, ShopVoucher voucher) {
        voucher.setUsageLimit(null);

        ShopVoucherSummaryResponse summary = converter.toSummaryResponse(voucher, 0L);

        assertThat(summary.getAvailable()).isFalse();
        assertThat(summary.getRemainingSeconds()).isNull();
    }

    @Test
    void toSummaryResponseList_shouldUseVoucherIdsForCountsAndDefaultMissingCounts() {
        ShopVoucher first = shopVoucher();
        first.setId(9L);
        first.setTitle("First");
        ShopVoucher second = shopVoucher();
        second.setId(2L);
        second.setTitle("Second");

        List<ShopVoucherSummaryResponse> result = converter.toSummaryResponseList(
            List.of(first, second),
            Map.of(9L, 10L, 99L, 100L)
        );

        assertThat(result)
            .usingRecursiveComparison()
            .isEqualTo(
                List.of(
                    ShopVoucherSummaryResponse.builder()
                        .id(9L)
                        .title("First")
                        .available(false)
                        .build(),
                    ShopVoucherSummaryResponse.builder()
                        .id(2L)
                        .title("Second")
                        .available(true)
                        .build()
                )
            );
    }

    @Test
    void toSummaryResponseList_shouldReturnEmptyList_whenInputIsEmpty() {
        assertThat(converter.toSummaryResponseList(List.of(), Map.of())).isEmpty();
    }

    @Test
    void toDetailResponse_shouldMapAllConfigurationFieldsAndRemainingUsage() {
        ShopVoucher voucher = shopVoucher();
        voucher.setDescription("Description");
        voucher.setVoucherCode("CODE");
        voucher.setMinimumSpend(new BigDecimal("50"));
        voucher.setMaximumDiscount(new BigDecimal("20"));

        ShopVoucherDetailResponse result = converter.toDetailResponse(voucher, 3L);

        assertThat(result)
            .usingRecursiveComparison()
            .isEqualTo(
                ShopVoucherDetailResponse.builder()
                    .id(8L)
                    .shopId(2L)
                    .title("Shop discount")
                    .description("Description")
                    .voucherCode("CODE")
                    .discountType(DiscountType.PERCENTAGE)
                    .discountValue(new BigDecimal("10"))
                    .minimumSpend(new BigDecimal("50"))
                    .maximumDiscount(new BigDecimal("20"))
                    .usageLimit(10)
                    .remainingUsage(7)
                    .available(true)
                    .build()
            );
    }

    @Test
    void toDetailResponse_shouldCalculateRemainingTime_whenVoucherHasActiveExpiry() {
        ShopVoucher voucher = activeShopVoucher();
        LocalDateTime before = LocalDateTime.now();

        ShopVoucherDetailResponse result = converter.toDetailResponse(voucher, 0L);

        LocalDateTime after = LocalDateTime.now();

        assertThat(result.getValidUntil()).isEqualTo(FUTURE);
        assertThat(result.getRemainingSeconds()).isBetween(
            Duration.between(after, FUTURE).getSeconds(),
            Duration.between(before, FUTURE).getSeconds()
        );
    }

    @ParameterizedTest(name = "limit={0}, used={1}, remaining={2}, available={3}")
    @CsvSource(
        value = {
            "10,0,10,true",
            "10,9,1,true",
            "10,10,0,false",
            "10,11,0,false",
            "0,0,0,false",
            "NULL,100,NULL,true",
        },
        nullValues = "NULL"
    )
    void toDetailResponse_shouldReflectQuotaAndRemainingUsage(
        Integer limit,
        long used,
        Integer remaining,
        boolean available
    ) {
        ShopVoucher voucher = shopVoucher();
        voucher.setUsageLimit(limit);

        ShopVoucherDetailResponse detail = converter.toDetailResponse(voucher, used);

        assertThat(detail.getAvailable()).isEqualTo(available);
        assertThat(detail.getUsageLimit()).isEqualTo(limit);
        assertThat(detail.getRemainingUsage()).isEqualTo(remaining);
        assertThat(detail.getRemainingSeconds()).isNull();
    }

    @ParameterizedTest(name = "{0}")
    @MethodSource("inactiveVouchers")
    void toDetailResponse_shouldRejectInactivePeriod(String description, ShopVoucher voucher) {
        voucher.setUsageLimit(null);

        ShopVoucherDetailResponse detail = converter.toDetailResponse(voucher, 0L);

        assertThat(detail.getAvailable()).isFalse();
        assertThat(detail.getRemainingSeconds()).isNull();
    }

    static Stream<Arguments> inactiveVouchers() {
        return Stream.of(
            Arguments.of("not started", upcomingShopVoucher()),
            Arguments.of("expired", expiredShopVoucher())
        );
    }
}
