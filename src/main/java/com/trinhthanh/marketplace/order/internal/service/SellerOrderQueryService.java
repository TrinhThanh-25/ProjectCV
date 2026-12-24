package com.trinhthanh.marketplace.order.internal.service;

import com.trinhthanh.marketplace.identity.id.UserId;
import com.trinhthanh.marketplace.order.exception.OrderErrorCode;
import com.trinhthanh.marketplace.order.internal.entity.Order;
import com.trinhthanh.marketplace.order.internal.entity.enums.OrderStatus;
import com.trinhthanh.marketplace.order.internal.repository.CheckoutRepository;
import com.trinhthanh.marketplace.order.internal.repository.OrderRepository;
import com.trinhthanh.marketplace.order.internal.repository.OrderSummaryRow;
import com.trinhthanh.marketplace.order.internal.repository.StatusCountRow;
import com.trinhthanh.marketplace.payment.api.OrderPayment;
import com.trinhthanh.marketplace.payment.api.PaymentApi;
import com.trinhthanh.marketplace.shared.error.ResourceNotFoundException;
import com.trinhthanh.marketplace.shared.paging.OffsetPage;
import com.trinhthanh.marketplace.shared.paging.OffsetPageRequest;
import com.trinhthanh.marketplace.shop.api.ShopApi;
import com.trinhthanh.marketplace.shop.api.ShopSummary;
import com.trinhthanh.marketplace.shop.id.ShopId;
import java.util.Arrays;
import java.util.EnumSet;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Set;
import java.util.UUID;
import java.util.stream.Collectors;
import org.jspecify.annotations.Nullable;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageRequest;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/**
 * Reads the caller's Shop's Orders (ADR-0017: the Shop comes from {@link ShopApi#sellerShop}, so a Seller without one
 * gets {@code SHOP_NOT_FOUND}). Orders not yet paid ({@code AWAITING_PAYMENT}, {@code EXPIRED}) are never reachable,
 * and another Shop's Order answers as unknown.
 */
@Service
public class SellerOrderQueryService {

    private static final Set<OrderStatus> VISIBLE =
            EnumSet.complementOf(EnumSet.of(OrderStatus.AWAITING_PAYMENT, OrderStatus.EXPIRED));

    private final OrderRepository orders;
    private final CheckoutRepository checkouts;
    private final ShopApi shops;
    private final PaymentApi payments;

    SellerOrderQueryService(OrderRepository orders, CheckoutRepository checkouts, ShopApi shops, PaymentApi payments) {
        this.orders = orders;
        this.checkouts = checkouts;
        this.shops = shops;
        this.payments = payments;
    }

    /** A page of the Shop's Orders, newest first, in one status or, without one, in every visible status. */
    @Transactional(readOnly = true)
    public OffsetPage<OrderSummaryView> list(UserId seller, @Nullable String status, OffsetPageRequest page) {
        UUID shopId = shopOf(seller);
        // Asking for a status the Seller never sees finds nothing.
        Set<OrderStatus> statuses = status == null
                ? VISIBLE
                : (VISIBLE.contains(OrderStatus.valueOf(status))
                        ? EnumSet.of(OrderStatus.valueOf(status))
                        : EnumSet.noneOf(OrderStatus.class));
        if (statuses.isEmpty()) {
            return OffsetPage.of(List.of(), page, 0);
        }
        Page<OrderSummaryRow> found = orders.shopPage(shopId, statuses, PageRequest.of(page.page(), page.size()));
        return OffsetPage.of(OrderSummaries.of(found.getContent(), orders, shops), page, found.getTotalElements());
    }

    /** How many of the Shop's Orders have each visible status, zero included, in the lifecycle's order. */
    @Transactional(readOnly = true)
    public List<StatusCountView> counts(UserId seller) {
        Map<OrderStatus, Long> counted = orders.shopCounts(shopOf(seller)).stream()
                .collect(Collectors.toMap(StatusCountRow::status, StatusCountRow::count));
        return Arrays.stream(OrderStatus.values())
                .filter(VISIBLE::contains)
                .map(status -> new StatusCountView(status.name(), counted.getOrDefault(status, 0L)))
                .toList();
    }

    /**
     * One of the Shop's visible Orders.
     *
     * @throws ResourceNotFoundException with {@code ORDER_NOT_FOUND} if it is unknown, another Shop's or not yet paid
     */
    @Transactional(readOnly = true)
    public OrderDetailView detail(UserId seller, UUID orderId) {
        UUID shopId = shopOf(seller);
        Order order = orders.findByIdAndShopId(orderId, shopId)
                .filter(found -> VISIBLE.contains(found.getStatus()))
                .orElseThrow(() -> new ResourceNotFoundException(OrderErrorCode.ORDER_NOT_FOUND));
        ShopSummary shop =
                Objects.requireNonNull(shops.shops(List.of(new ShopId(shopId))).get(new ShopId(shopId)));
        OrderPayment payment = Objects.requireNonNull(
                payments.lines(List.of(order.getId())).get(order.getId()), "Order without a Payment line");
        return OrderDetailView.of(
                order,
                shop,
                payment,
                checkouts.platformVoucherCodeOf(order.getCheckoutId()).orElse(null));
    }

    private UUID shopOf(UserId seller) {
        return shops.sellerShop(seller).id().value();
    }
}
