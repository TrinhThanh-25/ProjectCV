package com.trinhthanh.marketplace.order.internal.service;

import com.trinhthanh.marketplace.order.internal.entity.Checkout;
import com.trinhthanh.marketplace.order.internal.entity.Order;
import com.trinhthanh.marketplace.order.internal.entity.enums.OrderStatus;
import com.trinhthanh.marketplace.order.internal.repository.CheckoutRepository;
import com.trinhthanh.marketplace.order.internal.repository.OrderRepository;
import com.trinhthanh.marketplace.promotion.api.PromotionApi;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Propagation;
import org.springframework.transaction.annotation.Transactional;

/**
 * Gives back the vouchers of a just-cancelled Order, in the lock order of concurrency.md: the Platform voucher (under
 * the Checkout's row lock), then the Shop voucher. Callers run it before releasing Stock.
 */
@Component
class OrderVoucherRelease {

    private final CheckoutRepository checkouts;
    private final OrderRepository orders;
    private final PromotionApi promotion;

    OrderVoucherRelease(CheckoutRepository checkouts, OrderRepository orders, PromotionApi promotion) {
        this.checkouts = checkouts;
        this.orders = orders;
        this.promotion = promotion;
    }

    @Transactional(propagation = Propagation.MANDATORY)
    void onCancelled(Order order) {
        Checkout checkout = checkouts.findForUpdate(order.getCheckoutId()).orElseThrow();
        // The Checkout lock makes the "every Order cancelled" read exact: the last two cancels take turns.
        if (checkout.getPlatformVoucherCode() != null
                && !orders.existsByCheckoutIdAndStatusNot(checkout.getId(), OrderStatus.CANCELLED)) {
            promotion.releasePlatform(checkout.getId());
        }
        if (order.getShopVoucherCode() != null) {
            promotion.releaseShop(order.getId());
        }
    }
}
