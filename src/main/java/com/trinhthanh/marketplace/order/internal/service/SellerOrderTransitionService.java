package com.trinhthanh.marketplace.order.internal.service;

import com.trinhthanh.marketplace.identity.id.UserId;
import com.trinhthanh.marketplace.inventory.api.InventoryApi;
import com.trinhthanh.marketplace.order.exception.OrderErrorCode;
import com.trinhthanh.marketplace.order.internal.entity.Order;
import com.trinhthanh.marketplace.order.internal.entity.enums.CancelReason;
import com.trinhthanh.marketplace.order.internal.entity.enums.CancelledBy;
import com.trinhthanh.marketplace.order.internal.entity.enums.OrderAction;
import com.trinhthanh.marketplace.order.internal.entity.enums.OrderStatus;
import com.trinhthanh.marketplace.order.internal.repository.OrderRepository;
import com.trinhthanh.marketplace.payment.api.PaymentApi;
import com.trinhthanh.marketplace.shared.error.DomainException;
import com.trinhthanh.marketplace.shared.error.ResourceNotFoundException;
import com.trinhthanh.marketplace.shop.api.ShopApi;
import java.time.Clock;
import java.util.EnumSet;
import java.util.Set;
import java.util.UUID;
import lombok.extern.slf4j.Slf4j;
import org.jspecify.annotations.Nullable;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/**
 * The Seller's transitions of their Shop's Orders. Each is one UPDATE guarded by the expected status and the Shop
 * (concurrency.md#conditional-updates); its side effects run only when a row changed. When none did, the Order is
 * reloaded: it answers as done if it already has the target status, else 409 {@code ORDER_INVALID_TRANSITION}.
 * An Order not yet paid, or another Shop's, answers as unknown.
 */
@Slf4j
@Service
public class SellerOrderTransitionService {

    private static final Set<OrderStatus> UNPAID = EnumSet.of(OrderStatus.AWAITING_PAYMENT, OrderStatus.EXPIRED);

    private final OrderRepository orders;
    private final ShopApi shops;
    private final InventoryApi inventory;
    private final PaymentApi payments;
    private final Clock clock;
    private final OrderEvents events;
    private final OrderVoucherRelease vouchers;

    SellerOrderTransitionService(
            OrderRepository orders,
            ShopApi shops,
            InventoryApi inventory,
            PaymentApi payments,
            Clock clock,
            OrderEvents events,
            OrderVoucherRelease vouchers) {
        this.vouchers = vouchers;
        this.orders = orders;
        this.shops = shops;
        this.inventory = inventory;
        this.payments = payments;
        this.clock = clock;
        this.events = events;
    }

    /** Order confirmation: {@code AWAITING_CONFIRMATION} to {@code CONFIRMED}. */
    @Transactional
    public void confirm(UserId seller, UUID orderId) {
        UUID shopId = shops.sellerShop(seller).id().value();
        OrderAction action = OrderAction.CONFIRM;
        int changed = orders.confirm(
                orderId, shopId, OrderStatus.AWAITING_CONFIRMATION, action.to(), clock.instant(), seller.value());
        settle(changed, orderId, shopId, OrderStatus.AWAITING_CONFIRMATION, action);
    }

    /** Shipping: {@code CONFIRMED} to {@code SHIPPED}, taking the goods out of Stock. A repeat keeps the first values. */
    @Transactional
    public void ship(UserId seller, UUID orderId, @Nullable String carrierName, @Nullable String trackingNumber) {
        UUID shopId = shops.sellerShop(seller).id().value();
        OrderAction action = OrderAction.SHIP;
        int changed = orders.ship(
                orderId,
                shopId,
                OrderStatus.CONFIRMED,
                action.to(),
                carrierName,
                trackingNumber,
                clock.instant(),
                seller.value());
        if (settle(changed, orderId, shopId, OrderStatus.CONFIRMED, action)) {
            inventory.commit(orderId);
            events.shipped(orders.findByIdAndShopId(orderId, shopId).orElseThrow());
        }
    }

    /** Cancellation by the Seller, from {@code AWAITING_CONFIRMATION} or {@code CONFIRMED}: the Stock goes back, the line is voided. */
    @Transactional
    public void cancel(UserId seller, UUID orderId, CancelReason reason, @Nullable String note) {
        UUID shopId = shops.sellerShop(seller).id().value();
        OrderAction action = OrderAction.SELLER_CANCEL;
        int changed = orders.cancelByShop(
                orderId,
                shopId,
                EnumSet.of(OrderStatus.AWAITING_CONFIRMATION, OrderStatus.CONFIRMED),
                action.to(),
                CancelledBy.SELLER,
                reason,
                note,
                clock.instant(),
                seller.value());
        if (settle(changed, orderId, shopId, OrderStatus.AWAITING_CONFIRMATION, action)) {
            Order cancelled = orders.findByIdAndShopId(orderId, shopId).orElseThrow();
            vouchers.onCancelled(cancelled);
            inventory.release(orderId);
            payments.voidLine(orderId);
            events.cancelled(cancelled, CancelledBy.SELLER, reason);
        }
    }

    /** Whether this call changed the Order: false when it already had the target status. */
    private boolean settle(int changed, UUID orderId, UUID shopId, OrderStatus from, OrderAction action) {
        if (changed == 1) {
            log.info("Order {} {} -> {} by SELLER", orderId, from, action.to());
            return true;
        }
        Order current = orders.findByIdAndShopId(orderId, shopId)
                .filter(found -> !UNPAID.contains(found.getStatus()))
                .orElseThrow(() -> new ResourceNotFoundException(OrderErrorCode.ORDER_NOT_FOUND));
        if (current.getStatus() != action.to()) {
            throw new DomainException(OrderErrorCode.ORDER_INVALID_TRANSITION);
        }
        return false;
    }
}
