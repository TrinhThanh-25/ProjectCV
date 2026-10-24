package com.example.demo.promotion.validator;

import com.example.demo.order.entity.Checkout;
import com.example.demo.order.entity.Order;
import com.example.demo.order.exception.InvalidCheckoutStateException;
import com.example.demo.order.exception.InvalidOrderTotalException;
import com.example.demo.promotion.entity.PlatformVoucher;
import com.example.demo.promotion.entity.PlatformVoucherRedemption;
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
public class PlatformVoucherValidator {

    public void validateCheckoutForDiscount(Checkout checkout) {
        if (checkout == null || checkout.getOrders() == null || checkout.getOrders().isEmpty()) {
            throw new InvalidCheckoutStateException(
                "Checkout and its orders must be provided to calculate applied discount"
            );
        }
    }

    public void validateAppliedDiscount(BigDecimal discount) {
        if (discount.signum() <= 0) {
            throw new VoucherNotApplicableException(
                "Platform voucher does not discount this checkout"
            );
        }
    }

    public void validateExistingRedemption(
        PlatformVoucherRedemption existing,
        PlatformVoucher voucher
    ) {
        if (!Objects.equals(existing.getPlatformVoucher().getId(), voucher.getId())) {
            throw new VoucherRedemptionConflictException(
                "Checkout already has a different platform voucher redeemed"
            );
        }
    }

    public void validateSavedCheckout(Checkout checkout) {
        if (
            checkout == null ||
            checkout.getId() == null ||
            checkout.getUser() == null ||
            checkout.getUser().getId() == null ||
            checkout.getOrders() == null ||
            checkout.getOrders().isEmpty() ||
            checkout
                .getOrders()
                .stream()
                .anyMatch(
                    order ->
                        order == null ||
                        order.getId() == null ||
                        order.getCheckout() == null ||
                        !Objects.equals(order.getCheckout().getId(), checkout.getId())
                )
        ) {
            throw new InvalidCheckoutStateException(
                "Checkout and its orders must be valid and associated with each other"
            );
        }
    }

    public void validateActive(PlatformVoucher voucher) {
        if (!VoucherUtils.isActive(voucher.getValidFrom(), voucher.getValidUntil())) {
            throw new VoucherInactiveException("Platform voucher is not active");
        }
    }

    public void validateQuota(PlatformVoucher voucher, long usedCount) {
        if (!VoucherUtils.hasRemainingUsage(voucher.getUsageLimit(), usedCount)) {
            throw new VoucherQuotaExceededException("Platform voucher usage limit exceeded");
        }
    }

    public void validateDiscountConfiguration(PlatformVoucher voucher) {
        if (
            voucher == null ||
            !VoucherUtils.isDiscountConfigurationValid(
                voucher.getDiscountType(),
                voucher.getDiscountValue(),
                voucher.getMinimumSpend(),
                voucher.getMaximumDiscount()
            )
        ) {
            throw new InvalidVoucherConfigurationException(
                "Platform voucher discount configuration is invalid"
            );
        }
    }

    public void validateOrderTotals(Order order) {
        if (
            order == null ||
            order.getMerchandiseTotal() == null ||
            order.getDiscountTotal() == null ||
            order.getMerchandiseTotal().signum() < 0 ||
            order.getDiscountTotal().signum() < 0 ||
            order.getDiscountTotal().compareTo(order.getMerchandiseTotal()) > 0
        ) {
            throw new InvalidOrderTotalException(
                "Order totals are invalid: merchandise total and discount total must be non-negative, and discount total cannot exceed merchandise total"
            );
        }
    }
}
