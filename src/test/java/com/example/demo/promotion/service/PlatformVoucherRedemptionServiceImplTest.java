package com.example.demo.promotion.service;

import static com.example.demo.testdata.common.MoneyTestData.money;
import static com.example.demo.testdata.order.OrderTestData.pendingCheckout;
import static com.example.demo.testdata.promotion.VoucherTestData.platformVoucher;
import static com.example.demo.testdata.promotion.VoucherTestData.platformVoucherRedemption;
import static com.example.demo.testdata.promotion.VoucherTestData.userPlatformVoucher;
import static org.assertj.core.api.Assertions.assertThat;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.mockito.Mockito.any;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;

import com.example.demo.order.entity.Checkout;
import com.example.demo.promotion.entity.PlatformVoucher;
import com.example.demo.promotion.entity.PlatformVoucherRedemption;
import com.example.demo.promotion.entity.UserPlatformVoucher;
import com.example.demo.promotion.exception.VoucherQuotaExceededException;
import com.example.demo.promotion.exception.VoucherRedemptionConflictException;
import com.example.demo.promotion.repository.PlatformVoucherRedemptionRepository;
import com.example.demo.promotion.service.impl.PlatformVoucherRedemptionServiceImpl;
import com.example.demo.promotion.validator.PlatformVoucherValidator;
import java.math.BigDecimal;
import java.util.Optional;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

@ExtendWith(MockitoExtension.class)
class PlatformVoucherRedemptionServiceImplTest {

    @Mock
    PlatformVoucherService platformVoucherService;

    @Mock
    PlatformVoucherRedemptionRepository platformVoucherRedemptionRepository;

    @Mock
    UserPlatformVoucherService userPlatformVoucherService;

    private PlatformVoucherRedemptionServiceImpl service;

    @BeforeEach
    void setup() {
        service = new PlatformVoucherRedemptionServiceImpl(
            new PlatformVoucherValidator(),
            platformVoucherService,
            userPlatformVoucherService,
            platformVoucherRedemptionRepository
        );
    }

    @Test
    void createPlatformVoucherRedemption_shouldReturnNull_whenVoucherIsAbsent() {
        assertThat(service.createPlatformVoucherRedemption(null, null)).isNull();

        verifyNoInteractions(
            platformVoucherRedemptionRepository,
            platformVoucherService,
            userPlatformVoucherService
        );
    }

    @Test
    void createPlatformVoucherRedemption_shouldReuseExistingRedemptionWithoutConsumingAgain() {
        Checkout target = pendingCheckout();
        PlatformVoucher voucher = platformVoucher();
        PlatformVoucherRedemption existing = platformVoucherRedemption(
            target,
            voucher,
            money("9.00")
        );
        when(platformVoucherRedemptionRepository.findByCheckoutId(5L)).thenReturn(
            Optional.of(existing)
        );

        assertThat(service.createPlatformVoucherRedemption(target, voucher)).isSameAs(existing);

        verifyNoInteractions(platformVoucherService, userPlatformVoucherService);
    }

    @Test
    void createPlatformVoucherRedemption_shouldRejectConflictingExistingVoucher() {
        Checkout target = pendingCheckout();
        PlatformVoucher voucher = platformVoucher();
        PlatformVoucher other = platformVoucher();
        other.setId(99L);
        PlatformVoucherRedemption existing = platformVoucherRedemption(
            target,
            other,
            money("9.00")
        );
        when(platformVoucherRedemptionRepository.findByCheckoutId(5L)).thenReturn(
            Optional.of(existing)
        );

        assertThrows(VoucherRedemptionConflictException.class, () ->
            service.createPlatformVoucherRedemption(target, voucher)
        );

        verify(platformVoucherRedemptionRepository, never()).saveAndFlush(any());
    }

    @Test
    void createPlatformVoucherRedemption_shouldSaveDiscountSnapshotAndAssociateCheckout() {
        Checkout target = pendingCheckout();
        PlatformVoucher voucher = platformVoucher();
        givenCurrentVoucher(voucher);
        UserPlatformVoucher allocation = userPlatformVoucher(voucher, 2);
        when(userPlatformVoucherService.getUserPlatformVoucherEntityForUpdate(1L, 7L)).thenReturn(
            allocation
        );
        when(platformVoucherRedemptionRepository.saveAndFlush(any())).thenAnswer(i ->
            i.getArgument(0)
        );
        PlatformVoucherRedemption redemption = service.createPlatformVoucherRedemption(
            target,
            voucher
        );

        assertThat(redemption.getCheckout()).isSameAs(target);
        assertThat(redemption.getPlatformVoucher()).isSameAs(voucher);
        assertThat(redemption.getAppliedDiscount()).isEqualByComparingTo("9.00");
        assertThat(redemption.getRedeemedAt()).isNotNull();
        assertThat(voucher.getUsageLimit()).isEqualTo(10);

        assertThat(target.getPlatformVoucherRedemption()).isSameAs(redemption);

        verify(userPlatformVoucherService).consumeUserPlatformVoucher(allocation);
    }

    @Test
    void createPlatformVoucherRedemption_shouldRejectRedemptionWithoutWrites_whenQuotaIsExhausted() {
        Checkout target = pendingCheckout();
        PlatformVoucher voucher = platformVoucher();
        givenCurrentVoucher(voucher);
        when(
            platformVoucherRedemptionRepository.countByPlatformVoucherId(voucher.getId())
        ).thenReturn(10L);

        assertThrows(VoucherQuotaExceededException.class, () ->
            service.createPlatformVoucherRedemption(target, voucher)
        );

        verify(platformVoucherRedemptionRepository, never()).saveAndFlush(any());
    }

    @Test
    void calculateAppliedDiscount_shouldReturnZero_whenVoucherIsAbsent() {
        assertThat(service.calculateAppliedDiscount(null, null)).isEqualTo(BigDecimal.ZERO);

        verifyNoInteractions(
            platformVoucherRedemptionRepository,
            platformVoucherService,
            userPlatformVoucherService
        );
    }

    @Test
    void calculateAppliedDiscount_shouldExcludeShipping() {
        Checkout target = pendingCheckout();
        PlatformVoucher voucher = platformVoucher();

        assertThat(service.calculateAppliedDiscount(target, voucher)).isEqualByComparingTo("9.00");
    }

    @Test
    void calculateAppliedDiscount_shouldReturnZero_whenMinimumSpendIsNotMet() {
        Checkout target = pendingCheckout();
        PlatformVoucher voucher = platformVoucher();
        voucher.setMinimumSpend(money("1000"));

        assertThat(service.calculateAppliedDiscount(target, voucher)).isZero();
    }

    private void givenCurrentVoucher(PlatformVoucher voucher) {
        when(platformVoucherService.getPlatformVoucherEntity(voucher.getId())).thenReturn(voucher);
        when(platformVoucherService.getPlatformVoucherEntityForUpdate(voucher.getId())).thenReturn(voucher);
    }
}
