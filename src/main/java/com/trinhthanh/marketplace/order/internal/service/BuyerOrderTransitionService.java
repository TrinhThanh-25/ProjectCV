package com.trinhthanh.marketplace.order.internal.service;

import com.trinhthanh.marketplace.identity.id.UserId;
import com.trinhthanh.marketplace.inventory.api.InventoryApi;
import com.trinhthanh.marketplace.order.event.OrderCompletedEvent;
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
import java.time.Clock;
import java.util.EnumSet;
import java.util.Objects;
import java.util.Set;
import java.util.UUID;
import lombok.extern.slf4j.Slf4j;
import org.jspecify.annotations.Nullable;
import org.springframework.context.ApplicationEventPublisher;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/**
 * The Buyer's transitions of their own Orders. Like {@link SellerOrderTransitionService}, each is one UPDATE guarded
 * by the expected status and the Buyer; its side effects run only when a row changed, and a repeat answers as done.
 */
@Slf4j
@Service
public class BuyerOrderTransitionService {

    private static final Set<OrderStatus> UNPAID = EnumSet.of(OrderStatus.AWAITING_PAYMENT, OrderStatus.EXPIRED);

    private final OrderRepository orders;
    private final PaymentApi payments;
    private final InventoryApi inventory;
    private final ApplicationEventPublisher publisher;
    private final Clock clock;
    private final OrderEvents events;
    private final OrderVoucherRelease vouchers;

    BuyerOrderTransitionService(
            OrderRepository orders,
            PaymentApi payments,
            InventoryApi inventory,
            ApplicationEventPublisher publisher,
            Clock clock,
            OrderEvents events,
            OrderVoucherRelease vouchers) {
        this.vouchers = vouchers;
        this.orders = orders;
        this.inventory = inventory;
        this.payments = payments;
        this.publisher = publisher;
        this.clock = clock;
        this.events = events;
    }

    /** Cancellation by the Buyer, only before Order confirmation: the Stock goes back, the line is voided. */
    @Transactional
    public void cancel(UserId buyer, UUID orderId, @Nullable CancelReason reason, @Nullable String note) {
        OrderAction action = OrderAction.BUYER_CANCEL;
        int changed = orders.cancelByBuyer(
                orderId,
                EnumSet.of(OrderStatus.AWAITING_CONFIRMATION),
                action.to(),
                CancelledBy.BUYER,
                reason,
                note,
                clock.instant(),
                buyer.value());
        Order current = orders.findByIdAndBuyerId(orderId, buyer.value())
                .filter(found -> !UNPAID.contains(found.getStatus()))
                .orElseThrow(() -> new ResourceNotFoundException(OrderErrorCode.ORDER_NOT_FOUND));
        if (changed == 0) {
            if (current.getStatus() != action.to()) {
                throw new DomainException(OrderErrorCode.ORDER_INVALID_TRANSITION);
            }
            return;
        }
        log.info("Order {} {} -> {} by BUYER", orderId, OrderStatus.AWAITING_CONFIRMATION, action.to());
        vouchers.onCancelled(current);
        inventory.release(orderId);
        payments.voidLine(orderId);
        events.cancelled(current, CancelledBy.BUYER, reason);
    }

    /** Receipt: {@code SHIPPED} to {@code COMPLETED}; a COD line counts as collected. */
    @Transactional
    public void confirmReceipt(UserId buyer, UUID orderId) {
        OrderAction action = OrderAction.CONFIRM_RECEIPT;
        int changed = orders.complete(orderId, OrderStatus.SHIPPED, action.to(), clock.instant(), buyer.value());
        Order current = orders.findByIdAndBuyerId(orderId, buyer.value())
                .filter(found -> !UNPAID.contains(found.getStatus()))
                .orElseThrow(() -> new ResourceNotFoundException(OrderErrorCode.ORDER_NOT_FOUND));
        if (changed == 0) {
            if (current.getStatus() != action.to()) {
                throw new DomainException(OrderErrorCode.ORDER_INVALID_TRANSITION);
            }
            return;
        }
        log.info("Order {} {} -> {} by BUYER", orderId, OrderStatus.SHIPPED, action.to());
        onCompleted(current);
    }

    /**
     * Auto-completion: the same transition as {@link #confirmReceipt}, for the platform. Returns whether this call
     * completed the Order; false when a Buyer's confirm receipt (or another run) got there first.
     */
    @Transactional
    public boolean autoComplete(UUID orderId) {
        OrderAction action = OrderAction.AUTO_COMPLETE;
        if (orders.autoComplete(orderId, OrderStatus.SHIPPED, action.to(), clock.instant()) == 0) {
            return false;
        }
        log.info("Order {} {} -> {} by SYSTEM", orderId, OrderStatus.SHIPPED, action.to());
        onCompleted(orders.findById(orderId).orElseThrow());
        return true;
    }

    private void onCompleted(Order order) {
        payments.collect(order.getId());
        publisher.publishEvent(new OrderCompletedEvent(
                order.getId(),
                order.getShopId(),
                order.getItems().stream()
                        .map(item -> new OrderCompletedEvent.ItemEvent(
                                item.getVariantId(),
                                item.getProductId(),
                                item.getQuantity(),
                                item.getId(),
                                item.getProductName(),
                                item.getOptionValues(),
                                item.getImageId()))
                        .toList(),
                order.getBuyerId(),
                Objects.requireNonNull(order.getCompletedAt())));
    }
}
