package com.trinhthanh.marketplace.order.internal.entity;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import com.trinhthanh.marketplace.order.exception.OrderErrorCode;
import com.trinhthanh.marketplace.order.internal.entity.enums.OrderAction;
import com.trinhthanh.marketplace.order.internal.entity.enums.OrderStatus;
import com.trinhthanh.marketplace.shared.error.DomainException;
import com.trinhthanh.marketplace.shared.money.Money;
import java.time.Instant;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

/** The order-lifecycle state machine (seam 3): the spec's table and nothing else. */
class OrderTest {

    /** The spec's transitions after placing, written out independently of {@link OrderAction}. */
    private static final Map<OrderAction, Map<OrderStatus, OrderStatus>> TABLE = Map.of(
            OrderAction.PAYMENT_SUCCEEDED, Map.of(OrderStatus.AWAITING_PAYMENT, OrderStatus.AWAITING_CONFIRMATION),
            OrderAction.EXPIRE, Map.of(OrderStatus.AWAITING_PAYMENT, OrderStatus.EXPIRED),
            OrderAction.CONFIRM, Map.of(OrderStatus.AWAITING_CONFIRMATION, OrderStatus.CONFIRMED),
            OrderAction.SHIP, Map.of(OrderStatus.CONFIRMED, OrderStatus.SHIPPED),
            OrderAction.CONFIRM_RECEIPT, Map.of(OrderStatus.SHIPPED, OrderStatus.COMPLETED),
            OrderAction.AUTO_COMPLETE, Map.of(OrderStatus.SHIPPED, OrderStatus.COMPLETED),
            OrderAction.BUYER_CANCEL, Map.of(OrderStatus.AWAITING_CONFIRMATION, OrderStatus.CANCELLED),
            OrderAction.SELLER_CANCEL,
                    Map.of(
                            OrderStatus.AWAITING_CONFIRMATION, OrderStatus.CANCELLED,
                            OrderStatus.CONFIRMED, OrderStatus.CANCELLED));

    private static Order inStatus(OrderStatus status) throws ReflectiveOperationException {
        Order order = Order.placeCod(
                UUID.randomUUID(),
                UUID.randomUUID(),
                UUID.randomUUID(),
                new Order.Recipient("A", "0", "L"),
                List.of(new Order.ItemCopy(
                        UUID.randomUUID(), UUID.randomUUID(), "P", List.of(), null, Money.of("1", "VND"), 1)),
                Money.of("1", "VND"),
                Instant.EPOCH);
        var field = Order.class.getDeclaredField("status");
        field.setAccessible(true);
        field.set(order, status);
        return order;
    }

    @Test
    @DisplayName(
            "Seam 3: every status and action pair follows the table, and any other pair is ORDER_INVALID_TRANSITION")
    void everyStatusAndActionPair() throws Exception {
        for (OrderStatus status : OrderStatus.values()) {
            for (OrderAction action : OrderAction.values()) {
                Order order = inStatus(status);
                OrderStatus expected =
                        java.util.Objects.requireNonNull(TABLE.get(action)).get(status);
                if (expected != null) {
                    assertThat(order.statusAfter(action))
                            .as("%s on %s", action, status)
                            .isEqualTo(expected);
                } else {
                    assertThatThrownBy(() -> order.statusAfter(action))
                            .as("%s on %s", action, status)
                            .isInstanceOfSatisfying(
                                    DomainException.class,
                                    e -> assertThat(e.code()).isEqualTo(OrderErrorCode.ORDER_INVALID_TRANSITION));
                }
            }
        }
    }
}
