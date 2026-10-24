package com.example.demo.promotion.validator;

import com.example.demo.order.entity.Order;
import com.example.demo.order.exception.InvalidOrderStateException;
import com.example.demo.order.exception.InvalidOrderTotalException;
import com.example.demo.promotion.entity.ShopVoucher;
import com.example.demo.promotion.entity.ShopVoucherRedemption;
import com.example.demo.promotion.exception.InvalidVoucherConfigurationException;
import com.example.demo.promotion.exception.VoucherInactiveException;
import com.example.demo.promotion.exception.VoucherNotApplicableException;
import com.example.demo.promotion.exception.VoucherQuotaExceededException;
import com.example.demo.promotion.exception.VoucherRedemptionConflictException;
import com.example.demo.promotion.util.VoucherUtils;
import java.math.BigDecimal;
import java.util.Objects;
import org.springframework.stereotype.Component;

@Component
public class ShopVoucherValidator {

    public void validateAppliedDiscount(BigDecimal discount) {
        if (discount.signum() <= 0) {
            throw new VoucherNotApplicableException("Shop voucher does not discount this order");
        }
    }

    public void validateExistingRedemption(ShopVoucherRedemption existing, ShopVoucher voucher) {
        if (!Objects.equals(existing.getShopVoucher().getId(), voucher.getId())) {
            throw new VoucherRedemptionConflictException(
                "Order already consumed a different shop voucher"
            );
        }
    }

    public void validateSavedOrder(Order order) {
        if (
            order == null ||
            order.getId() == null ||
            order.getCheckout() == null ||
            order.getCheckout().getId() == null ||
            order.getShop() == null
        ) {
            throw new InvalidOrderStateException(
                "Order and checkout must be saved before consuming a voucher"
            );
        }
    }

    public void validateActive(ShopVoucher voucher) {
        if (!VoucherUtils.isActive(voucher.getValidFrom(), voucher.getValidUntil())) {
            throw new VoucherInactiveException("Shop voucher is not active");
        }
    }

    public void validateQuota(ShopVoucher voucher, long usedCount) {
        if (!VoucherUtils.hasRemainingUsage(voucher.getUsageLimit(), usedCount)) {
            throw new VoucherQuotaExceededException("Shop voucher usage limit has been reached");
        }
    }

    public void validateDiscountInput(Order order, ShopVoucher voucher) {
        if (
            order == null ||
            order.getMerchandiseTotal() == null ||
            order.getMerchandiseTotal().signum() < 0
        ) {
            throw new InvalidOrderTotalException("Order merchandise total is invalid");
        }
        if (
            voucher == null ||
            order.getShop() == null ||
            voucher.getShop() == null ||
            order.getShop().getId() == null ||
            !Objects.equals(order.getShop().getId(), voucher.getShop().getId())
        ) {
            throw new VoucherNotApplicableException("Shop voucher must belong to the order's shop");
        }
        if (
            !VoucherUtils.isDiscountConfigurationValid(
                voucher.getDiscountType(),
                voucher.getDiscountValue(),
                voucher.getMinimumSpend(),
                voucher.getMaximumDiscount()
            )
        ) {
            throw new InvalidVoucherConfigurationException(
                "Shop voucher discount configuration is invalid"
            );
        }
    }
}
