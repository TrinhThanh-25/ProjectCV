package com.trinhthanh.marketplace.order.internal.service;

import com.trinhthanh.marketplace.cart.api.CartApi;
import com.trinhthanh.marketplace.cart.api.CheckoutItem;
import com.trinhthanh.marketplace.identity.api.IdentityApi;
import com.trinhthanh.marketplace.identity.exception.IdentityErrorCode;
import com.trinhthanh.marketplace.identity.id.UserId;
import com.trinhthanh.marketplace.inventory.api.InventoryApi;
import com.trinhthanh.marketplace.inventory.api.ReservationLine;
import com.trinhthanh.marketplace.order.exception.OrderErrorCode;
import com.trinhthanh.marketplace.order.internal.entity.Checkout;
import com.trinhthanh.marketplace.order.internal.entity.Order;
import com.trinhthanh.marketplace.order.internal.repository.CheckoutRepository;
import com.trinhthanh.marketplace.order.internal.repository.OrderRepository;
import com.trinhthanh.marketplace.payment.api.NewPaymentLine;
import com.trinhthanh.marketplace.payment.api.PaymentApi;
import com.trinhthanh.marketplace.payment.api.PaymentMethod;
import com.trinhthanh.marketplace.payment.api.PaymentSummary;
import com.trinhthanh.marketplace.platform.api.IdempotencyApi;
import com.trinhthanh.marketplace.platform.api.IdempotentRequest;
import com.trinhthanh.marketplace.platform.api.NamedLimitApi;
import com.trinhthanh.marketplace.platform.api.RateLimitApi;
import com.trinhthanh.marketplace.shared.error.DomainException;
import com.trinhthanh.marketplace.shared.money.Money;
import com.trinhthanh.marketplace.shop.id.ShopId;
import com.trinhthanh.marketplace.user.api.AddressApi;
import com.trinhthanh.marketplace.user.api.AddressCopy;
import com.trinhthanh.marketplace.user.id.AddressId;
import java.time.Clock;
import java.time.Instant;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/**
 * Turns the selected items of a Buyer's Cart into one Order per Shop, in one local transaction (ADR-0007): the Cart
 * read and removal, the Reservations, the Checkout, its Orders and its Payment commit together or not at all. Locks in
 * a fixed order: the User row (through {@link CartApi}), then the Stock rows in ascending Variant ID. The required
 * {@code Idempotency-Key} is claimed in the same transaction, so a retry answers the first Checkout and a refusal leaves
 * the key free.
 */
@Slf4j
@Service
public class CheckoutService {

    /** The entry of {@code marketplace.rate-limit.limits} that holds the per-User checkout limit. */
    static final String CHECKOUT_LIMIT = "checkout-user";

    private final IdentityApi identity;
    private final CartApi cart;
    private final AddressApi addresses;
    private final InventoryApi inventory;
    private final PaymentApi payments;
    private final CheckoutRepository checkouts;
    private final OrderRepository orders;
    private final Money shippingFee;
    private final Clock clock;
    private final NamedLimitApi checkoutLimit;
    private final IdempotencyApi idempotency;
    private final OrderEvents events;

    CheckoutService(
            IdentityApi identity,
            CartApi cart,
            AddressApi addresses,
            InventoryApi inventory,
            PaymentApi payments,
            CheckoutRepository checkouts,
            OrderRepository orders,
            ShippingFee shippingFee,
            Clock clock,
            RateLimitApi rateLimits,
            IdempotencyApi idempotency,
            OrderEvents events) {
        this.identity = identity;
        this.cart = cart;
        this.addresses = addresses;
        this.inventory = inventory;
        this.payments = payments;
        this.checkouts = checkouts;
        this.orders = orders;
        this.shippingFee = shippingFee.perOrder();
        this.clock = clock;
        this.checkoutLimit = rateLimits.limit(CHECKOUT_LIMIT);
        this.idempotency = idempotency;
        this.events = events;
    }

    /**
     * Checks out the caller's selected Cart items to one of their Addresses, cash on delivery. The rate limit is taken
     * before the key is claimed, so a replay counts toward it too.
     */
    @Transactional
    public CheckoutView checkoutCod(UserId buyer, AddressId addressId, IdempotentRequest key) {
        checkoutLimit.take(buyer.value().toString());
        return idempotency.execute(
                IdempotencyApi.scope(buyer.value(), "checkout"),
                key,
                CheckoutView.class,
                () -> place(buyer, addressId));
    }

    private CheckoutView place(UserId buyer, AddressId addressId) {
        if (!identity.isEmailVerified(buyer)) {
            throw new DomainException(IdentityErrorCode.IDENTITY_EMAIL_NOT_VERIFIED);
        }
        List<CheckoutItem> items = cart.selectedForCheckout(buyer);
        if (items.isEmpty()) {
            throw new DomainException(OrderErrorCode.ORDER_NO_SELECTED_ITEMS);
        }
        List<UnavailableItem> unavailable = new ArrayList<>();
        for (CheckoutItem item : items) {
            if (item.unavailableReason() != null) {
                unavailable.add(new UnavailableItem(item.cartItemId(), item.unavailableReason()));
            }
        }
        if (!unavailable.isEmpty()) {
            throw new DomainException(
                    OrderErrorCode.ORDER_ITEMS_UNAVAILABLE,
                    OrderErrorCode.ORDER_ITEMS_UNAVAILABLE.description(),
                    Map.of(),
                    Map.of("items", unavailable));
        }
        AddressCopy address = addresses
                .find(buyer, addressId)
                .orElseThrow(() -> new DomainException(OrderErrorCode.ORDER_ADDRESS_NOT_FOUND));

        Instant now = clock.instant();
        Checkout checkout = checkouts.save(Checkout.place(buyer.value(), now));
        Order.Recipient recipient = new Order.Recipient(address.recipientName(), address.phone(), address.line());
        Map<ShopId, List<Order.ItemCopy>> byShop = new LinkedHashMap<>();
        for (CheckoutItem item : items) {
            byShop.computeIfAbsent(item.shopId(), shop -> new ArrayList<>())
                    .add(new Order.ItemCopy(
                            item.variantId(),
                            item.productId(),
                            item.productName(),
                            item.optionValues(),
                            item.imageId(),
                            item.unitPrice(),
                            item.quantity()));
        }
        List<Order> placed = orders.saveAll(byShop.entrySet().stream()
                .map(shop -> Order.placeCod(
                        checkout.getId(),
                        shop.getKey().value(),
                        buyer.value(),
                        recipient,
                        shop.getValue(),
                        shippingFee,
                        now))
                .toList());

        inventory.reserve(placed.stream()
                .flatMap(order -> order.getItems().stream()
                        .map(item -> new ReservationLine(order.getId(), item.getVariantId(), item.getQuantity())))
                .toList());
        PaymentSummary payment = payments.create(
                checkout.getId(),
                PaymentMethod.COD,
                placed.stream()
                        .map(order -> new NewPaymentLine(order.getId(), order.getPayableTotal()))
                        .toList());
        cart.remove(buyer, items.stream().map(CheckoutItem::cartItemId).toList());
        events.placed(placed);
        log.info("Checkout {} placed by User {} with {} Orders", checkout.getId(), buyer.value(), placed.size());
        return CheckoutView.of(checkout, placed, payment);
    }
}
