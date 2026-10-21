package com.example.demo.cart.validator;

import static com.example.demo.testdata.promotion.VoucherTestData.activePlatformVoucher;
import static com.example.demo.testdata.promotion.VoucherTestData.activeShopVoucher;
import static com.example.demo.testdata.promotion.VoucherTestData.userPlatformVoucher;
import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;

import com.example.demo.promotion.converter.ShopVoucherConverter;
import com.example.demo.promotion.converter.UserPlatformVoucherConverter;
import com.example.demo.promotion.dto.response.PlatformVoucherSummaryResponse;
import com.example.demo.promotion.dto.response.ShopVoucherSummaryResponse;
import com.example.demo.promotion.entity.PlatformVoucher;
import com.example.demo.promotion.entity.ShopVoucher;
import com.example.demo.promotion.entity.UserPlatformVoucher;
import java.math.BigDecimal;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.extension.ExtendWith;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;
import org.junit.jupiter.params.provider.NullSource;
import org.junit.jupiter.params.provider.ValueSource;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

@ExtendWith(MockitoExtension.class)
class CartVoucherValidatorTest {

    @Mock
    private ShopVoucherConverter shopVoucherConverter;

    @Mock
    private UserPlatformVoucherConverter userPlatformVoucherConverter;

    private CartVoucherValidator validator;

    @BeforeEach
    void setUp() {
        validator = new CartVoucherValidator(shopVoucherConverter, userPlatformVoucherConverter);
    }

    @ParameterizedTest(name = "subtotal={0}, minimum={1}")
    @CsvSource(value = { "100,50", "50,50", "100,NULL" }, nullValues = "NULL")
    void validatePlatformEligibility_shouldAcceptAvailableVoucher_whenMinimumSpendIsMet(
        BigDecimal subtotal,
        BigDecimal minimum
    ) {
        PlatformVoucher voucher = activePlatformVoucher();
        voucher.setMinimumSpend(minimum);
        UserPlatformVoucher allocation = userPlatformVoucher(voucher, 2);
        when(userPlatformVoucherConverter.toSummaryResponse(allocation, 3L)).thenReturn(
            PlatformVoucherSummaryResponse.builder().available(true).build()
        );

        assertThat(
            validator.validatePlatformEligibility(subtotal, voucher, allocation, 3L)
        ).isTrue();
    }

    @ParameterizedTest(name = "ineligible subtotal={0}")
    @ValueSource(strings = { "30", "0", "-1" })
    void validatePlatformEligibility_shouldRejectWithoutConverting_whenMinimumSpendIsNotMet(
        BigDecimal subtotal
    ) {
        PlatformVoucher voucher = activePlatformVoucher();
        voucher.setMinimumSpend(new BigDecimal("50"));

        assertThat(
            validator.validatePlatformEligibility(
                subtotal,
                voucher,
                userPlatformVoucher(voucher, 2),
                0L
            )
        ).isFalse();

        verifyNoInteractions(userPlatformVoucherConverter, shopVoucherConverter);
    }

    @ParameterizedTest(name = "available={0}")
    @NullSource
    @ValueSource(booleans = false)
    void validatePlatformEligibility_shouldReject_whenVoucherIsUnavailable(Boolean available) {
        PlatformVoucher voucher = activePlatformVoucher();
        voucher.setMinimumSpend(new BigDecimal("50"));
        UserPlatformVoucher allocation = userPlatformVoucher(voucher, 2);
        when(userPlatformVoucherConverter.toSummaryResponse(allocation, 3L)).thenReturn(
            PlatformVoucherSummaryResponse.builder().available(available).build()
        );

        assertThat(
            validator.validatePlatformEligibility(new BigDecimal("100"), voucher, allocation, 3L)
        ).isFalse();
    }

    @ParameterizedTest(name = "subtotal={0}, minimum={1}")
    @CsvSource(value = { "100,50", "50,50", "100,NULL" }, nullValues = "NULL")
    void validateShopEligibility_shouldAcceptAvailableVoucher_whenMinimumSpendIsMet(
        BigDecimal subtotal,
        BigDecimal minimum
    ) {
        ShopVoucher voucher = activeShopVoucher();
        voucher.setMinimumSpend(minimum);
        when(shopVoucherConverter.toSummaryResponse(voucher, 3L)).thenReturn(
            ShopVoucherSummaryResponse.builder().available(true).build()
        );

        assertThat(validator.validateShopEligibility(subtotal, voucher, 3L)).isTrue();
    }

    @ParameterizedTest(name = "ineligible subtotal={0}")
    @ValueSource(strings = { "30", "0", "-1" })
    void validateShopEligibility_shouldRejectWithoutConverting_whenMinimumSpendIsNotMet(
        BigDecimal subtotal
    ) {
        ShopVoucher voucher = activeShopVoucher();
        voucher.setMinimumSpend(new BigDecimal("50"));

        assertThat(validator.validateShopEligibility(subtotal, voucher, 0L)).isFalse();

        verifyNoInteractions(shopVoucherConverter, userPlatformVoucherConverter);
    }

    @ParameterizedTest(name = "available={0}")
    @NullSource
    @ValueSource(booleans = false)
    void validateShopEligibility_shouldReject_whenVoucherIsUnavailable(Boolean available) {
        ShopVoucher voucher = activeShopVoucher();
        voucher.setMinimumSpend(new BigDecimal("50"));
        when(shopVoucherConverter.toSummaryResponse(voucher, 3L)).thenReturn(
            ShopVoucherSummaryResponse.builder().available(available).build()
        );

        assertThat(validator.validateShopEligibility(new BigDecimal("100"), voucher, 3L)).isFalse();
    }
}
