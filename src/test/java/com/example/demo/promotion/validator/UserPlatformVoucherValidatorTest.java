package com.example.demo.promotion.validator;

import static com.example.demo.testdata.promotion.VoucherTestData.availableUserPlatformVoucher;
import static com.example.demo.testdata.promotion.VoucherTestData.expiredUserPlatformVoucher;
import static com.example.demo.testdata.promotion.VoucherTestData.upcomingPlatformVoucher;
import static com.example.demo.testdata.promotion.VoucherTestData.userPlatformVoucher;
import static org.junit.jupiter.api.Assertions.assertDoesNotThrow;
import static org.junit.jupiter.api.Assertions.assertThrows;

import com.example.demo.promotion.entity.UserPlatformVoucher;
import com.example.demo.promotion.exception.VoucherInactiveException;
import com.example.demo.promotion.exception.VoucherQuotaExceededException;
import java.util.stream.Stream;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.Arguments;
import org.junit.jupiter.params.provider.MethodSource;
import org.junit.jupiter.params.provider.NullSource;
import org.junit.jupiter.params.provider.ValueSource;

class UserPlatformVoucherValidatorTest {

    private final UserPlatformVoucherValidator validator = new UserPlatformVoucherValidator();

    @Test
    void validateUserPlatformVoucher_shouldRejectMissingAllocation() {
        assertThrows(VoucherQuotaExceededException.class, () ->
            validator.validateUserPlatformVoucher(null)
        );
    }

    @ParameterizedTest(name = "allocation quantity={0} must be present and positive")
    @NullSource
    @ValueSource(ints = { 0, -1 })
    void validateUserPlatformVoucher_shouldRejectMissingOrNonPositiveQuantity(Integer quantity) {
        UserPlatformVoucher allocation = availableUserPlatformVoucher();
        allocation.setQuantity(quantity);

        assertThrows(VoucherQuotaExceededException.class, () ->
            validator.validateUserPlatformVoucher(allocation)
        );
    }

    @Test
    void validateUserPlatformVoucher_shouldAcceptPositiveActiveAllocation() {
        UserPlatformVoucher allocation = availableUserPlatformVoucher();
        allocation.setQuantity(1);

        assertDoesNotThrow(() -> validator.validateUserPlatformVoucher(allocation));
    }

    @ParameterizedTest(name = "{0}")
    @MethodSource("inactiveVouchers")
    void validateUserPlatformVoucher_shouldRejectVoucherOutsideValidityPeriod(
        String scenario,
        UserPlatformVoucher allocation
    ) {
        assertThrows(VoucherInactiveException.class, () ->
            validator.validateUserPlatformVoucher(allocation)
        );
    }

    static Stream<Arguments> inactiveVouchers() {
        return Stream.of(
            Arguments.of("allocated voucher expired", expiredUserPlatformVoucher()),
            Arguments.of(
                "allocated voucher has not started",
                userPlatformVoucher(upcomingPlatformVoucher(), 1)
            )
        );
    }
}
