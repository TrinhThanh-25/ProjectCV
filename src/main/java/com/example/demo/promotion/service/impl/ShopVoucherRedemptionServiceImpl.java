package com.example.demo.promotion.service.impl;

import com.example.demo.order.entity.Order;
import com.example.demo.promotion.entity.ShopVoucher;
import com.example.demo.promotion.entity.ShopVoucherRedemption;
import com.example.demo.promotion.repository.ShopVoucherRedemptionRepository;
import com.example.demo.promotion.service.ShopVoucherRedemptionService;
import com.example.demo.promotion.service.ShopVoucherService;
import com.example.demo.promotion.util.VoucherDiscountCalculator;
import com.example.demo.promotion.validator.ShopVoucherValidator;
import java.math.BigDecimal;
import java.time.Instant;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
@RequiredArgsConstructor
public class ShopVoucherRedemptionServiceImpl implements ShopVoucherRedemptionService {

    private final ShopVoucherValidator shopVoucherValidator;
    private final ShopVoucherService shopVoucherService;
    private final ShopVoucherRedemptionRepository repository;

    @Override
    @Transactional
    public ShopVoucherRedemption createShopVoucherRedemption(Order order, ShopVoucher voucher) {
        if (voucher == null) {
            return null;
        }
        shopVoucherValidator.validateSavedOrder(order);
        ShopVoucherRedemption existing = repository.findByOrderId(order.getId()).orElse(null);
        if (existing != null) {
            shopVoucherValidator.validateExistingRedemption(existing, voucher);
            return existing;
        }
        ShopVoucher currentVoucher = shopVoucherService.getShopVoucherEntity(
            order.getShop().getId(),
            voucher.getId()
        );
        if (currentVoucher.getUsageLimit() != null) {
            currentVoucher = shopVoucherService.getShopVoucherEntityForUpdate(
                order.getShop().getId(),
                voucher.getId()
            );
        }
        shopVoucherValidator.validateActive(currentVoucher);
        if (currentVoucher.getUsageLimit() != null) {
            shopVoucherValidator.validateQuota(
                currentVoucher,
                repository.countByShopVoucherId(currentVoucher.getId())
            );
        }
        BigDecimal discount = calculateAppliedDiscount(order, currentVoucher);
        shopVoucherValidator.validateAppliedDiscount(discount);
        ShopVoucherRedemption redemption = ShopVoucherRedemption.builder()
            .appliedDiscount(discount)
            .redeemedAt(Instant.now())
            .shopVoucher(currentVoucher)
            .order(order)
            .build();
        ShopVoucherRedemption saved = repository.saveAndFlush(redemption);
        // usageLimit remains the original cap; persisted records consume its quota.
        order.setShopVoucherRedemption(saved);
        return saved;
    }

    @Override
    public BigDecimal calculateAppliedDiscount(Order order, ShopVoucher voucher) {
        if (voucher == null) {
            return BigDecimal.ZERO;
        }
        shopVoucherValidator.validateDiscountInput(order, voucher);

        BigDecimal subtotal = order.getMerchandiseTotal();
        return VoucherDiscountCalculator.calculate(
            subtotal,
            voucher.getDiscountType(),
            voucher.getDiscountValue(),
            voucher.getMinimumSpend(),
            voucher.getMaximumDiscount()
        );
    }
}
