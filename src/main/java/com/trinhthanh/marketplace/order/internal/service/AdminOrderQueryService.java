package com.trinhthanh.marketplace.order.internal.service;

import com.trinhthanh.marketplace.order.exception.OrderErrorCode;
import com.trinhthanh.marketplace.order.internal.entity.Order;
import com.trinhthanh.marketplace.order.internal.entity.enums.OrderStatus;
import com.trinhthanh.marketplace.order.internal.repository.CheckoutRepository;
import com.trinhthanh.marketplace.order.internal.repository.OrderRepository;
import com.trinhthanh.marketplace.order.internal.repository.OrderSummaryRow;
import com.trinhthanh.marketplace.payment.api.OrderPayment;
import com.trinhthanh.marketplace.payment.api.PaymentApi;
import com.trinhthanh.marketplace.shared.error.ResourceNotFoundException;
import com.trinhthanh.marketplace.shared.paging.OffsetPage;
import com.trinhthanh.marketplace.shared.paging.OffsetPageRequest;
import com.trinhthanh.marketplace.shop.api.ShopApi;
import com.trinhthanh.marketplace.shop.api.ShopSummary;
import com.trinhthanh.marketplace.shop.id.ShopId;
import java.util.List;
import java.util.Objects;
import java.util.UUID;
import org.jspecify.annotations.Nullable;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageRequest;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/** What an Admin reads about Orders: every Order of any status, and any one's detail with its Buyer. Nothing changes. */
@Service
public class AdminOrderQueryService {

    private final OrderRepository orders;
    private final CheckoutRepository checkouts;
    private final ShopApi shops;
    private final PaymentApi payments;

    AdminOrderQueryService(OrderRepository orders, CheckoutRepository checkouts, ShopApi shops, PaymentApi payments) {
        this.orders = orders;
        this.checkouts = checkouts;
        this.shops = shops;
        this.payments = payments;
    }

    /** A page of Orders, newest first, narrowed by each filter that is given. */
    @Transactional(readOnly = true)
    public OffsetPage<OrderSummaryView> list(
            @Nullable String status, @Nullable UUID shopId, @Nullable UUID buyerId, OffsetPageRequest page) {
        OrderStatus wanted = status == null ? null : OrderStatus.valueOf(status);
        Page<OrderSummaryRow> found =
                orders.adminPage(wanted, shopId, buyerId, PageRequest.of(page.page(), page.size()));
        return OffsetPage.of(OrderSummaries.of(found.getContent(), orders, shops), page, found.getTotalElements());
    }

    /**
     * One Order, whatever its status.
     *
     * @throws ResourceNotFoundException with {@code ORDER_NOT_FOUND} if it is unknown
     */
    @Transactional(readOnly = true)
    public AdminOrderDetailView detail(UUID orderId) {
        Order order = orders.findWithItemsById(orderId)
                .orElseThrow(() -> new ResourceNotFoundException(OrderErrorCode.ORDER_NOT_FOUND));
        ShopId shopId = new ShopId(order.getShopId());
        ShopSummary shop = Objects.requireNonNull(shops.shops(List.of(shopId)).get(shopId));
        OrderPayment payment = Objects.requireNonNull(
                payments.lines(List.of(order.getId())).get(order.getId()), "Order without a Payment line");
        return new AdminOrderDetailView(
                order.getBuyerId(),
                OrderDetailView.of(
                        order,
                        shop,
                        payment,
                        checkouts.platformVoucherCodeOf(order.getCheckoutId()).orElse(null)));
    }
}
