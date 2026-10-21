package com.example.demo.promotion.converter;

import static com.example.demo.testdata.common.TimeTestData.FUTURE;
import static com.example.demo.testdata.common.TimeTestData.PAST;
import static com.example.demo.testdata.promotion.VoucherTestData.activePlatformVoucher;
import static com.example.demo.testdata.promotion.VoucherTestData.expiredPlatformVoucher;
import static com.example.demo.testdata.promotion.VoucherTestData.platformVoucher;
import static com.example.demo.testdata.promotion.VoucherTestData.upcomingPlatformVoucher;
import static org.assertj.core.api.Assertions.assertThat;

import com.example.demo.promotion.dto.response.PlatformVoucherDetailResponse;
import com.example.demo.promotion.dto.response.PlatformVoucherSummaryResponse;
import com.example.demo.promotion.entity.PlatformVoucher;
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

class PlatformVoucherConverterTest {

    private final PlatformVoucherConverter converter = new PlatformVoucherConverter();

    @Test
    void toSummaryResponse_shouldMapAllSummaryFieldsAndRemainingTime() {
        PlatformVoucher voucher = activePlatformVoucher();
        LocalDateTime before = LocalDateTime.now();

        PlatformVoucherSummaryResponse result = converter.toSummaryResponse(voucher, 3L);

        LocalDateTime after = LocalDateTime.now();

        assertThat(result)
            .usingRecursiveComparison()
            .ignoringFields("remainingSeconds")
            .isEqualTo(
                PlatformVoucherSummaryResponse.builder()
                    .id(7L)
                    .title("Platform discount")
                    .validFrom(PAST)
                    .validUntil(FUTURE)
                    .quantity(null)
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
        PlatformVoucher voucher = platformVoucher();
        voucher.setUsageLimit(limit);

        PlatformVoucherSummaryResponse summary = converter.toSummaryResponse(voucher, used);

        assertThat(summary.getAvailable()).isEqualTo(available);
        assertThat(summary.getRemainingSeconds()).isNull();
    }

    @ParameterizedTest(name = "{0}")
    @MethodSource("inactiveVouchers")
    void toSummaryResponse_shouldRejectInactivePeriod(String description, PlatformVoucher voucher) {
        voucher.setUsageLimit(null);

        PlatformVoucherSummaryResponse summary = converter.toSummaryResponse(voucher, 0L);

        assertThat(summary.getAvailable()).isFalse();
        assertThat(summary.getRemainingSeconds()).isNull();
    }

    @Test
    void toSummaryResponseList_shouldUseVoucherIdsForCountsAndDefaultMissingCounts() {
        PlatformVoucher first = platformVoucher();
        first.setId(9L);
        first.setTitle("First");
        PlatformVoucher second = platformVoucher();
        second.setId(2L);
        second.setTitle("Second");

        List<PlatformVoucherSummaryResponse> result = converter.toSummaryResponseList(
            List.of(first, second),
            Map.of(9L, 10L, 99L, 100L)
        );

        assertThat(result)
            .usingRecursiveComparison()
            .isEqualTo(
                List.of(
                    PlatformVoucherSummaryResponse.builder()
                        .id(9L)
                        .title("First")
                        .available(false)
                        .build(),
                    PlatformVoucherSummaryResponse.builder()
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
    void toDetailResponse_shouldMapAllVoucherConfigurationFields() {
        PlatformVoucher voucher = platformVoucher();
        voucher.setDescription("Description");
        voucher.setVoucherCode("CODE");
        voucher.setMinimumSpend(new BigDecimal("50"));
        voucher.setMaximumDiscount(new BigDecimal("20"));

        PlatformVoucherDetailResponse result = converter.toDetailResponse(voucher, 3L);

        assertThat(result)
            .usingRecursiveComparison()
            .isEqualTo(
                PlatformVoucherDetailResponse.builder()
                    .id(7L)
                    .title("Platform discount")
                    .description("Description")
                    .voucherCode("CODE")
                    .discountType(DiscountType.PERCENTAGE)
                    .discountValue(new BigDecimal("10"))
                    .minimumSpend(new BigDecimal("50"))
                    .maximumDiscount(new BigDecimal("20"))
                    .usageLimit(10)
                    .quantity(null)
                    .available(true)
                    .build()
            );
    }

    @Test
    void toDetailResponse_shouldCalculateRemainingTime_whenVoucherHasActiveExpiry() {
        PlatformVoucher voucher = activePlatformVoucher();
        LocalDateTime before = LocalDateTime.now();

        PlatformVoucherDetailResponse result = converter.toDetailResponse(voucher, 0L);

        LocalDateTime after = LocalDateTime.now();

        assertThat(result.getValidUntil()).isEqualTo(FUTURE);
        assertThat(result.getRemainingSeconds()).isBetween(
            Duration.between(after, FUTURE).getSeconds(),
            Duration.between(before, FUTURE).getSeconds()
        );
        assertThat(result.getAvailable()).isTrue();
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
    void toDetailResponse_shouldReflectQuota(Integer limit, long used, boolean available) {
        PlatformVoucher voucher = platformVoucher();
        voucher.setUsageLimit(limit);

        PlatformVoucherDetailResponse detail = converter.toDetailResponse(voucher, used);

        assertThat(detail.getAvailable()).isEqualTo(available);
        assertThat(detail.getUsageLimit()).isEqualTo(limit);
        assertThat(detail.getRemainingSeconds()).isNull();
    }

    @ParameterizedTest(name = "{0}")
    @MethodSource("inactiveVouchers")
    void toDetailResponse_shouldRejectInactivePeriod(String description, PlatformVoucher voucher) {
        voucher.setUsageLimit(null);

        PlatformVoucherDetailResponse detail = converter.toDetailResponse(voucher, 0L);

        assertThat(detail.getAvailable()).isFalse();
        assertThat(detail.getRemainingSeconds()).isNull();
    }

    static Stream<Arguments> inactiveVouchers() {
        return Stream.of(
            Arguments.of("not started", upcomingPlatformVoucher()),
            Arguments.of("expired", expiredPlatformVoucher())
        );
    }
}
