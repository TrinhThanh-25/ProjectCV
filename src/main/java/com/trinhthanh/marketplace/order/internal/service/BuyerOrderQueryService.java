package com.trinhthanh.marketplace.order.internal.service;

import com.trinhthanh.marketplace.identity.id.UserId;
import com.trinhthanh.marketplace.order.exception.OrderErrorCode;
import com.trinhthanh.marketplace.order.internal.entity.Order;
import com.trinhthanh.marketplace.order.internal.entity.enums.CancelReason;
import com.trinhthanh.marketplace.order.internal.entity.enums.CancelledBy;
import com.trinhthanh.marketplace.order.internal.entity.enums.OrderStatus;
import com.trinhthanh.marketplace.order.internal.repository.OrderItemRow;
import com.trinhthanh.marketplace.order.internal.repository.OrderRepository;
import com.trinhthanh.marketplace.order.internal.repository.OrderSummaryRow;
import com.trinhthanh.marketplace.order.internal.repository.StatusCountRow;
import com.trinhthanh.marketplace.payment.api.OrderPayment;
import com.trinhthanh.marketplace.payment.api.PaymentApi;
import com.trinhthanh.marketplace.shared.error.ResourceNotFoundException;
import com.trinhthanh.marketplace.shared.paging.KeysetPage;
import com.trinhthanh.marketplace.shared.paging.KeysetPageRequest;
import com.trinhthanh.marketplace.shop.api.ShopApi;
import com.trinhthanh.marketplace.shop.api.ShopSummary;
import com.trinhthanh.marketplace.shop.id.ShopId;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.EnumSet;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Set;
import java.util.UUID;
import java.util.stream.Collectors;
import org.jspecify.annotations.Nullable;
import org.springframework.data.domain.Limit;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/**
 * Reads a Buyer's Orders. Every read is scoped to the caller, so another Buyer's Order answers as unknown. Each list
 * page and each detail takes a fixed number of queries: the Orders, their items, one {@link ShopApi#shops} call and,
 * for the detail, one {@link PaymentApi#lines} call.
 */
@Service
public class BuyerOrderQueryService {

    /** What the list shows without a status filter: every status but {@code EXPIRED}, which the Buyer never paid. */
    private static final Set<OrderStatus> DEFAULT_STATUSES = EnumSet.complementOf(EnumSet.of(OrderStatus.EXPIRED));

    private final OrderRepository orders;
    private final ShopApi shops;
    private final PaymentApi payments;

    BuyerOrderQueryService(OrderRepository orders, ShopApi shops, PaymentApi payments) {
        this.orders = orders;
        this.shops = shops;
        this.payments = payments;
    }

    /**
     * A page of the Buyer's Orders, newest first, in one status or, without one, in every status but {@code EXPIRED}.
     * The status and the cursor have already been checked by the caller.
     */
    @Transactional(readOnly = true)
    public KeysetPage<OrderSummaryView> list(UserId buyer, @Nullable String status, KeysetPageRequest page) {
        Set<OrderStatus> statuses = status == null ? DEFAULT_STATUSES : EnumSet.of(OrderStatus.valueOf(status));
        // One row more than the page tells whether another page follows.
        Limit limit = Limit.of(page.size() + 1);
        List<OrderSummaryRow> rows;
        if (page.cursor() == null) {
            rows = orders.buyerFirstPage(buyer.value(), statuses, limit);
        } else {
            OrderCursor after = OrderCursor.decode(page.cursor());
            rows = orders.buyerPageAfter(buyer.value(), statuses, after.placedAt(), after.id(), limit);
        }
        boolean more = rows.size() > page.size();
        List<OrderSummaryRow> shown = more ? rows.subList(0, page.size()) : rows;
        @Nullable String next = more
                ? new OrderCursor(shown.getLast().placedAt(), shown.getLast().id()).encode()
                : null;
        if (shown.isEmpty()) {
            return new KeysetPage<>(List.of(), next);
        }

        Map<UUID, List<OrderSummaryView.Item>> itemsByOrder =
                orders.itemsOf(shown.stream().map(OrderSummaryRow::id).toList()).stream()
                        .collect(Collectors.groupingBy(
                                OrderItemRow::orderId,
                                Collectors.mapping(
                                        item -> new OrderSummaryView.Item(
                                                item.productName(),
                                                item.optionValues(),
                                                item.imageId(),
                                                item.quantity()),
                                        Collectors.toList())));
        Map<ShopId, ShopSummary> shopsById = shops.shops(
                shown.stream().map(row -> new ShopId(row.shopId())).distinct().toList());
        return new KeysetPage<>(
                shown.stream()
                        .map(row -> {
                            ShopSummary shop = shopOf(shopsById, row.shopId());
                            return new OrderSummaryView(
                                    row.id(),
                                    row.shopId(),
                                    shop.name(),
                                    shop.slug(),
                                    row.status().name(),
                                    row.placedAt(),
                                    row.payableTotal().toMoney(),
                                    itemsByOrder.getOrDefault(row.id(), List.of()));
                        })
                        .toList(),
                next);
    }

    /** How many of the Buyer's Orders have each status but {@code EXPIRED}, zero included, in the lifecycle's order. */
    @Transactional(readOnly = true)
    public List<StatusCountView> counts(UserId buyer) {
        Map<OrderStatus, Long> counted = orders.buyerCounts(buyer.value()).stream()
                .collect(Collectors.toMap(StatusCountRow::status, StatusCountRow::count));
        List<StatusCountView> counts = new ArrayList<>();
        Arrays.stream(OrderStatus.values())
                .filter(DEFAULT_STATUSES::contains)
                .forEach(status -> counts.add(new StatusCountView(status.name(), counted.getOrDefault(status, 0L))));
        return counts;
    }

    /**
     * One of the Buyer's Orders with its items, Shop and Payment line.
     *
     * @throws ResourceNotFoundException with {@code ORDER_NOT_FOUND} if the Order is unknown or another Buyer's
     */
    @Transactional(readOnly = true)
    public OrderDetailView detail(UserId buyer, UUID orderId) {
        Order order = orders.findByIdAndBuyerId(orderId, buyer.value())
                .orElseThrow(() -> new ResourceNotFoundException(OrderErrorCode.ORDER_NOT_FOUND));
        ShopSummary shop = shopOf(shops.shops(List.of(new ShopId(order.getShopId()))), order.getShopId());
        // Checkout creates the line with its Order, so every Order has one.
        OrderPayment payment = Objects.requireNonNull(
                payments.lines(List.of(order.getId())).get(order.getId()), "Order without a Payment line");
        CancelledBy cancelledBy = order.getCancelledBy();
        CancelReason cancelReason = order.getCancelReason();
        return new OrderDetailView(
                order.getId(),
                order.getShopId(),
                shop.name(),
                shop.slug(),
                order.getStatus().name(),
                order.getMerchandiseTotal(),
                order.getShippingFee(),
                order.getPayableTotal(),
                order.getRecipientName(),
                order.getRecipientPhone(),
                order.getAddressLine(),
                order.getPlacedAt(),
                order.getConfirmedAt(),
                order.getShippedAt(),
                order.getCompletedAt(),
                order.getCancelledAt(),
                cancelledBy == null ? null : cancelledBy.name(),
                cancelReason == null ? null : cancelReason.name(),
                order.getCancelNote(),
                order.getCarrierName(),
                order.getTrackingNumber(),
                payment.method(),
                payment.lineStatus(),
                order.getItems().stream().map(CheckoutView.ItemView::of).toList());
    }

    /** An Order's Shop: the foreign key keeps it, and Shops are never deleted. */
    private static ShopSummary shopOf(Map<ShopId, ShopSummary> shopsById, UUID shopId) {
        return Objects.requireNonNull(shopsById.get(new ShopId(shopId)), "Order of an unknown Shop");
    }
}
