package com.example.demo.promotion.service;

import static com.example.demo.testdata.common.MoneyTestData.money;
import static com.example.demo.testdata.order.OrderTestData.order;
import static com.example.demo.testdata.promotion.VoucherTestData.shopVoucher;
import static com.example.demo.testdata.promotion.VoucherTestData.shopVoucherRedemption;
import static org.assertj.core.api.Assertions.assertThat;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.mockito.Mockito.any;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;

import com.example.demo.order.entity.Order;
import com.example.demo.promotion.entity.ShopVoucher;
import com.example.demo.promotion.entity.ShopVoucherRedemption;
import com.example.demo.promotion.exception.VoucherQuotaExceededException;
import com.example.demo.promotion.exception.VoucherRedemptionConflictException;
import com.example.demo.promotion.repository.ShopVoucherRedemptionRepository;
import com.example.demo.promotion.service.impl.ShopVoucherRedemptionServiceImpl;
import com.example.demo.promotion.validator.ShopVoucherValidator;
import java.math.BigDecimal;
import java.util.Optional;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

@ExtendWith(MockitoExtension.class)
class ShopVoucherRedemptionServiceImplTest {

    @Mock
    ShopVoucherService shopVoucherService;

    @Mock
    ShopVoucherRedemptionRepository shopVoucherRedemptionRepository;

    private ShopVoucherRedemptionServiceImpl service;

    @BeforeEach
    void setup() {
        service = new ShopVoucherRedemptionServiceImpl(
            new ShopVoucherValidator(),
            shopVoucherService,
            shopVoucherRedemptionRepository
        );
    }

    @Test
    void createShopVoucherRedemption_shouldReturnNull_whenVoucherIsAbsent() {
        assertThat(service.createShopVoucherRedemption(null, null)).isNull();

        verifyNoInteractions(shopVoucherRedemptionRepository, shopVoucherService);
    }

    @Test
    void createShopVoucherRedemption_shouldReuseExistingRedemptionWithoutConsumingAgain() {
        Order target = order();
        ShopVoucher voucher = shopVoucher();
        ShopVoucherRedemption existing = shopVoucherRedemption(target, voucher, money("10.00"));
        when(shopVoucherRedemptionRepository.findByOrderId(6L)).thenReturn(Optional.of(existing));

        assertThat(service.createShopVoucherRedemption(target, voucher)).isSameAs(existing);

        verifyNoInteractions(shopVoucherService);
    }

    @Test
    void createShopVoucherRedemption_shouldRejectConflictingExistingVoucher() {
        Order target = order();
        ShopVoucher voucher = shopVoucher();
        ShopVoucher other = shopVoucher();
        other.setId(99L);
        ShopVoucherRedemption existing = shopVoucherRedemption(target, other, money("10.00"));
        when(shopVoucherRedemptionRepository.findByOrderId(6L)).thenReturn(Optional.of(existing));

        assertThrows(VoucherRedemptionConflictException.class, () ->
            service.createShopVoucherRedemption(target, voucher)
        );

        verify(shopVoucherRedemptionRepository, never()).saveAndFlush(any());
    }

    @Test
    void createShopVoucherRedemption_shouldSaveDiscountSnapshotAndAssociateOrder() {
        Order target = order();
        ShopVoucher voucher = shopVoucher();
        givenCurrentVoucher(voucher);
        when(shopVoucherRedemptionRepository.saveAndFlush(any())).thenAnswer(i -> i.getArgument(0));
        ShopVoucherRedemption redemption = service.createShopVoucherRedemption(target, voucher);

        assertThat(redemption.getOrder()).isSameAs(target);
        assertThat(redemption.getShopVoucher()).isSameAs(voucher);
        assertThat(redemption.getAppliedDiscount()).isEqualByComparingTo("10.00");
        assertThat(redemption.getRedeemedAt()).isNotNull();
        assertThat(voucher.getUsageLimit()).isEqualTo(10);
        assertThat(target.getShopVoucherRedemption()).isSameAs(redemption);
    }

    @Test
    void createShopVoucherRedemption_shouldRejectRedemptionWithoutWrites_whenQuotaIsExhausted() {
        Order target = order();
        ShopVoucher voucher = shopVoucher();
        givenCurrentVoucher(voucher);
        when(shopVoucherRedemptionRepository.countByShopVoucherId(voucher.getId())).thenReturn(10L);

        assertThrows(VoucherQuotaExceededException.class, () ->
            service.createShopVoucherRedemption(target, voucher)
        );

        verify(shopVoucherRedemptionRepository, never()).saveAndFlush(any());
    }

    @Test
    void calculateAppliedDiscount_shouldReturnZero_whenVoucherIsAbsent() {
        assertThat(service.calculateAppliedDiscount(null, null)).isEqualTo(BigDecimal.ZERO);

        verifyNoInteractions(shopVoucherRedemptionRepository, shopVoucherService);
    }

    @Test
    void calculateAppliedDiscount_shouldExcludeShipping() {
        Order target = order();
        ShopVoucher voucher = shopVoucher();

        assertThat(service.calculateAppliedDiscount(target, voucher)).isEqualByComparingTo("10.00");
    }

    @Test
    void calculateAppliedDiscount_shouldReturnZero_whenMinimumSpendIsNotMet() {
        Order target = order();
        ShopVoucher voucher = shopVoucher();
        voucher.setMinimumSpend(money("1000"));

        assertThat(service.calculateAppliedDiscount(target, voucher)).isZero();
    }

    private void givenCurrentVoucher(ShopVoucher voucher) {
        Long shopId = voucher.getShop().getId();
        when(shopVoucherService.getShopVoucherEntity(shopId, voucher.getId())).thenReturn(voucher);
        when(shopVoucherService.getShopVoucherEntityForUpdate(shopId, voucher.getId())).thenReturn(voucher);
    }
}
