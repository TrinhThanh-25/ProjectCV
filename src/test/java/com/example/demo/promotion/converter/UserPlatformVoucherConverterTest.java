package com.example.demo.promotion.converter;

import static com.example.demo.testdata.promotion.VoucherTestData.platformVoucher;
import static com.example.demo.testdata.promotion.VoucherTestData.userPlatformVoucher;
import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.Mockito.when;

import com.example.demo.promotion.dto.response.PlatformVoucherDetailResponse;
import com.example.demo.promotion.dto.response.PlatformVoucherSummaryResponse;
import com.example.demo.promotion.entity.PlatformVoucher;
import com.example.demo.promotion.entity.UserPlatformVoucher;
import com.example.demo.promotion.enums.DiscountType;
import java.math.BigDecimal;
import java.time.Instant;
import java.time.temporal.ChronoUnit;
import java.util.List;
import java.util.Map;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

@ExtendWith(MockitoExtension.class)
class UserPlatformVoucherConverterTest {

    @Mock
    private PlatformVoucherConverter platformVoucherConverter;

    @InjectMocks
    private UserPlatformVoucherConverter converter;

    @ParameterizedTest(name = "global availability={0}, quantity={1} -> available={2}")
    @CsvSource(
        value = {
            "true,2,true",
            "true,1,true",
            "true,0,false",
            "true,-1,false",
            "true,NULL,false",
            "false,2,false",
            "NULL,2,false",
        },
        nullValues = "NULL"
    )
    void toSummaryResponse_shouldRequireBothGlobalAvailabilityAndPositiveUserQuantity(
        Boolean globallyAvailable,
        Integer quantity,
        boolean expectedAvailable
    ) {
        UserPlatformVoucher allocation = allocation(99L, 7L, quantity);
        PlatformVoucherSummaryResponse base = PlatformVoucherSummaryResponse.builder()
            .id(7L)
            .title("Voucher")
            .available(globallyAvailable)
            .quantity(null)
            .build();
        when(
            platformVoucherConverter.toSummaryResponse(allocation.getPlatformVoucher(), 3L)
        ).thenReturn(base);

        PlatformVoucherSummaryResponse result = converter.toSummaryResponse(allocation, 3L);

        assertThat(result)
            .usingRecursiveComparison()
            .isEqualTo(base.toBuilder().quantity(quantity).available(expectedAvailable).build());
        assertThat(result).isNotSameAs(base);
        assertThat(base.getQuantity()).isNull();
        assertThat(base.getAvailable()).isEqualTo(globallyAvailable);
    }

    @Test
    void toSummaryResponse_shouldPreserveAllBaseSummaryFields() {
        UserPlatformVoucher allocation = allocation(99L, 7L, 2);
        Instant from = Instant.parse("2024-12-31T17:00:00Z");
        PlatformVoucherSummaryResponse base = PlatformVoucherSummaryResponse.builder()
            .id(7L)
            .title("Voucher")
            .validFrom(from)
            .validUntil(from.plus(1, ChronoUnit.DAYS))
            .remainingSeconds(60L)
            .available(true)
            .build();
        when(
            platformVoucherConverter.toSummaryResponse(allocation.getPlatformVoucher(), 3L)
        ).thenReturn(base);

        PlatformVoucherSummaryResponse result = converter.toSummaryResponse(allocation, 3L);

        assertThat(result)
            .usingRecursiveComparison()
            .isEqualTo(base.toBuilder().quantity(2).build());
        assertThat(base.getQuantity()).isNull();
    }

    @Test
    void toSummaryResponseList_shouldLookupByVoucherIdAndDefaultMissingUsageCountsInInputOrder() {
        UserPlatformVoucher first = allocation(99L, 7L, 2);
        UserPlatformVoucher second = allocation(98L, 8L, 3);
        PlatformVoucherSummaryResponse firstBase = PlatformVoucherSummaryResponse.builder()
            .id(7L)
            .title("First")
            .available(false)
            .build();
        PlatformVoucherSummaryResponse secondBase = PlatformVoucherSummaryResponse.builder()
            .id(8L)
            .title("Second")
            .available(true)
            .build();
        when(
            platformVoucherConverter.toSummaryResponse(first.getPlatformVoucher(), 10L)
        ).thenReturn(firstBase);
        when(
            platformVoucherConverter.toSummaryResponse(second.getPlatformVoucher(), 0L)
        ).thenReturn(secondBase);

        List<PlatformVoucherSummaryResponse> result = converter.toSummaryResponseList(
            List.of(first, second),
            Map.of(7L, 10L, 99L, 99L)
        );

        assertThat(result)
            .usingRecursiveComparison()
            .isEqualTo(
                List.of(
                    firstBase.toBuilder().quantity(2).available(false).build(),
                    secondBase.toBuilder().quantity(3).available(true).build()
                )
            );
    }

    @Test
    void toSummaryResponseList_shouldReturnEmptyList_whenInputIsEmpty() {
        assertThat(converter.toSummaryResponseList(List.of(), Map.of())).isEmpty();
    }

    @ParameterizedTest(name = "global availability={0}, quantity={1} -> available={2}")
    @CsvSource(
        value = {
            "true,2,true",
            "true,0,false",
            "true,-1,false",
            "true,NULL,false",
            "false,2,false",
            "NULL,2,false",
        },
        nullValues = "NULL"
    )
    void toDetailResponse_shouldPreserveAllBaseFieldsAndApplyUserAvailability(
        Boolean globallyAvailable,
        Integer quantity,
        boolean expectedAvailable
    ) {
        UserPlatformVoucher allocation = allocation(99L, 7L, quantity);
        Instant from = Instant.parse("2024-12-31T17:00:00Z");
        PlatformVoucherDetailResponse base = PlatformVoucherDetailResponse.builder()
            .id(7L)
            .title("Voucher")
            .description("Description")
            .voucherCode("CODE")
            .discountType(DiscountType.PERCENTAGE)
            .discountValue(BigDecimal.TEN)
            .minimumSpend(BigDecimal.ONE)
            .maximumDiscount(BigDecimal.TEN)
            .validFrom(from)
            .validUntil(from.plus(1, ChronoUnit.DAYS))
            .remainingSeconds(60L)
            .usageLimit(10)
            .available(globallyAvailable)
            .build();
        when(
            platformVoucherConverter.toDetailResponse(allocation.getPlatformVoucher(), 3L)
        ).thenReturn(base);

        PlatformVoucherDetailResponse result = converter.toDetailResponse(allocation, 3L);

        assertThat(result)
            .usingRecursiveComparison()
            .isEqualTo(base.toBuilder().quantity(quantity).available(expectedAvailable).build());
        assertThat(result).isNotSameAs(base);
        assertThat(base.getQuantity()).isNull();
        assertThat(base.getAvailable()).isEqualTo(globallyAvailable);
    }

    private UserPlatformVoucher allocation(Long allocationId, Long voucherId, Integer quantity) {
        PlatformVoucher voucher = platformVoucher();
        voucher.setId(voucherId);
        UserPlatformVoucher allocation = userPlatformVoucher(voucher, quantity);
        allocation.setId(allocationId);
        return allocation;
    }
}
