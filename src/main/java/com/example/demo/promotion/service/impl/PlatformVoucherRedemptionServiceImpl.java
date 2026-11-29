package com.example.demo.promotion.service.impl;

import com.example.demo.order.entity.Checkout;
import com.example.demo.order.entity.Order;
import com.example.demo.promotion.entity.PlatformVoucher;
import com.example.demo.promotion.entity.PlatformVoucherRedemption;
import com.example.demo.promotion.entity.UserPlatformVoucher;
import com.example.demo.promotion.repository.PlatformVoucherRedemptionRepository;
import com.example.demo.promotion.service.PlatformVoucherRedemptionService;
import com.example.demo.promotion.service.PlatformVoucherService;
import com.example.demo.promotion.service.UserPlatformVoucherService;
import com.example.demo.promotion.util.VoucherDiscountCalculator;
import com.example.demo.promotion.validator.PlatformVoucherValidator;
import java.math.BigDecimal;
import java.time.Instant;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
@RequiredArgsConstructor
public class PlatformVoucherRedemptionServiceImpl implements PlatformVoucherRedemptionService {

    private final PlatformVoucherValidator platformVoucherValidator;
    private final PlatformVoucherService platformVoucherService;
    private final UserPlatformVoucherService userPlatformVoucherService;
    private final PlatformVoucherRedemptionRepository repository;

    @Override
    @Transactional
    public PlatformVoucherRedemption createPlatformVoucherRedemption(
        Checkout checkout,
        PlatformVoucher voucher
    ) {
        if (voucher == null) {
            return null;
        }
        platformVoucherValidator.validateSavedCheckout(checkout);
        PlatformVoucherRedemption existing = repository
            .findByCheckoutId(checkout.getId())
            .orElse(null);
        if (existing != null) {
            platformVoucherValidator.validateExistingRedemption(existing, voucher);
            return existing;
        }
        PlatformVoucher currentVoucher = platformVoucherService.getPlatformVoucherEntity(
            voucher.getId()
        );
        if (currentVoucher.getUsageLimit() != null) {
            currentVoucher = platformVoucherService.getPlatformVoucherEntityForUpdate(voucher.getId());
        }
        platformVoucherValidator.validateActive(currentVoucher);
        if (currentVoucher.getUsageLimit() != null) {
            platformVoucherValidator.validateQuota(
                currentVoucher,
                repository.countByPlatformVoucherId(currentVoucher.getId())
            );
        }
        UserPlatformVoucher allocation =
            userPlatformVoucherService.getUserPlatformVoucherEntityForUpdate(
                checkout.getUser().getId(),
                currentVoucher.getId()
            );
        BigDecimal discount = calculateAppliedDiscount(checkout, currentVoucher);
        platformVoucherValidator.validateAppliedDiscount(discount);
        PlatformVoucherRedemption redemption = PlatformVoucherRedemption.builder()
            .appliedDiscount(discount)
            .redeemedAt(Instant.now())
            .platformVoucher(currentVoucher)
            .checkout(checkout)
            .build();
        PlatformVoucherRedemption saved = repository.saveAndFlush(redemption);
        // usageLimit is the original global cap and must not be decremented.
        userPlatformVoucherService.consumeUserPlatformVoucher(allocation);
        checkout.setPlatformVoucherRedemption(saved);
        return saved;
    }

    @Override
    public BigDecimal calculateAppliedDiscount(Checkout checkout, PlatformVoucher voucher) {
        if (voucher == null) {
            return BigDecimal.ZERO;
        }
        platformVoucherValidator.validateCheckoutForDiscount(checkout);
        platformVoucherValidator.validateDiscountConfiguration(voucher);

        // Calculate on merchandise after shop discounts, excluding shipping and platform discount.
        BigDecimal eligibleSubtotal = BigDecimal.ZERO;
        for (Order order : checkout.getOrders()) {
            platformVoucherValidator.validateOrderTotals(order);
            eligibleSubtotal = eligibleSubtotal.add(
                order.getMerchandiseTotal().subtract(order.getDiscountTotal())
            );
        }
        return VoucherDiscountCalculator.calculate(
            eligibleSubtotal,
            voucher.getDiscountType(),
            voucher.getDiscountValue(),
            voucher.getMinimumSpend(),
            voucher.getMaximumDiscount()
        );
    }
}
