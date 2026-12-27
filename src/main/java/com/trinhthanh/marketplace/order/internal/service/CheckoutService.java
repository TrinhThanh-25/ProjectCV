package com.trinhthanh.marketplace.order.internal.service;

import com.trinhthanh.marketplace.cart.api.BuyNowBasket;
import com.trinhthanh.marketplace.cart.api.CartApi;
import com.trinhthanh.marketplace.cart.api.CheckoutCart;
import com.trinhthanh.marketplace.cart.api.CheckoutItem;
import com.trinhthanh.marketplace.cart.api.UnavailableReason;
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
import com.trinhthanh.marketplace.promotion.api.PromotionApi;
import com.trinhthanh.marketplace.promotion.api.Quote.Applied;
import com.trinhthanh.marketplace.promotion.api.Redemption;
import com.trinhthanh.marketplace.promotion.exception.PromotionErrorCode;
import com.trinhthanh.marketplace.shared.error.DomainException;
import com.trinhthanh.marketplace.shared.money.Money;
import com.trinhthanh.marketplace.shop.id.ShopId;
import com.trinhthanh.marketplace.user.api.AddressApi;
import com.trinhthanh.marketplace.user.api.AddressCopy;
import com.trinhthanh.marketplace.user.id.AddressId;
import java.time.Clock;
import java.time.Instant;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Set;
import java.util.UUID;
import java.util.stream.Collectors;
import lombok.extern.slf4j.Slf4j;
import org.jspecify.annotations.Nullable;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/**
 * Turns the selected items of a Buyer's Cart into one Order per Shop, in one local transaction (ADR-0007): the Cart
 * read and removal, the Redemptions, the Reservations, the Checkout, its Orders and its Payment commit together or not at all. Locks in
 * a fixed order: the User row (through {@link CartApi}), the Platform voucher, the Shop vouchers by ID (through
 * {@link PromotionApi#redeem}), then the Stock rows in ascending Variant ID. The required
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
    private final PromotionApi promotion;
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
            PromotionApi promotion,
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
        this.promotion = promotion;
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
    public CheckoutView checkoutCod(UserId buyer, AddressId addressId, IdempotentRequest key, @Nullable BuyNow buyNow) {
        checkoutLimit.take(buyer.value().toString());
        return idempotency.execute(
                IdempotencyApi.scope(buyer.value(), "checkout"),
                key,
                CheckoutView.class,
                () -> place(buyer, addressId, buyNow));
    }

    private CheckoutView place(UserId buyer, AddressId addressId, @Nullable BuyNow buyNow) {
        if (!identity.isEmailVerified(buyer)) {
            throw new DomainException(IdentityErrorCode.IDENTITY_EMAIL_NOT_VERIFIED);
        }
        CheckoutCart read;
        List<UnavailableItem> unavailable = new ArrayList<>();
        if (buyNow == null) {
            read = cart.selectedForCheckout(buyer);
            if (read.items().isEmpty()) {
                throw new DomainException(OrderErrorCode.ORDER_NO_SELECTED_ITEMS);
            }
        } else {
            BuyNowBasket basket = cart.buyNow(
                    buyer, buyNow.variantId(), buyNow.quantity(), buyNow.shopVoucherId(), buyNow.platformVoucherId());
            if (basket.ownShop()) {
                throw new DomainException(OrderErrorCode.ORDER_OWN_PRODUCT);
            }
            read = basket.cart();
            if (read.items().isEmpty()) {
                unavailable.add(new UnavailableItem(null, buyNow.variantId(), UnavailableReason.PRODUCT_UNAVAILABLE));
            }
        }
        List<CheckoutItem> items = read.items();
        for (CheckoutItem item : items) {
            if (item.unavailableReason() != null) {
                unavailable.add(new UnavailableItem(item.cartItemId(), item.variantId(), item.unavailableReason()));
            }
        }
        if (!unavailable.isEmpty()) {
            throw new DomainException(
                    OrderErrorCode.ORDER_ITEMS_UNAVAILABLE,
                    OrderErrorCode.ORDER_ITEMS_UNAVAILABLE.description(),
                    Map.of(),
                    Map.of("items", unavailable));
        }
        Set<ShopId> checkedOutShops = new HashSet<>();
        items.forEach(item -> checkedOutShops.add(item.shopId()));
        requireEligible(read, checkedOutShops);
        AddressCopy address = addresses
                .find(buyer, addressId)
                .orElseThrow(() -> new DomainException(OrderErrorCode.ORDER_ADDRESS_NOT_FOUND));

        Instant now = clock.instant();
        Applied platform = read.platform();
        Checkout checkout = checkouts.save(
                platform == null
                        ? Checkout.place(buyer.value(), now)
                        : Checkout.place(buyer.value(), now, platform.code(), read.platformDiscount()));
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
        List<Order> placed = new ArrayList<>();
        List<Redemption> redemptions = new ArrayList<>();
        for (Map.Entry<ShopId, List<Order.ItemCopy>> shop : byShop.entrySet()) {
            Order order = Order.placeCod(
                    checkout.getId(),
                    shop.getKey().value(),
                    buyer.value(),
                    recipient,
                    shop.getValue(),
                    shippingFee,
                    now);
            Applied voucher = read.shopVouchers().get(shop.getKey());
            if (voucher != null) {
                order.applyShopDiscount(voucher.savings(), voucher.code());
            }
            placed.add(order);
        }
        orders.saveAll(placed);
        // The Orders have their IDs now and nothing has been flushed, so the shares can still be set (the payable check
        // holds only for the final amounts).
        for (Order order : placed) {
            Applied voucher = read.shopVouchers().get(new ShopId(order.getShopId()));
            if (voucher != null) {
                redemptions.add(new Redemption(voucher.voucherId(), order.getId(), order.getShopDiscount()));
            }
        }
        if (platform != null) {
            Map<UUID, Money> shares = promotion.splitPlatformDiscount(
                    read.platformDiscount(),
                    placed.stream()
                            .collect(Collectors.toMap(
                                    Order::getId, o -> o.getMerchandiseTotal().subtract(o.getShopDiscount()))));
            placed.forEach(order -> order.applyPlatformDiscount(Objects.requireNonNull(shares.get(order.getId()))));
            redemptions.add(new Redemption(platform.voucherId(), null, read.platformDiscount()));
        }
        try {
            promotion.redeem(buyer, checkout.getId(), redemptions);
        } catch (DomainException refused) {
            if (refused.code() instanceof PromotionErrorCode reason
                    && refused.properties().get("voucherId") instanceof UUID voucherId) {
                throw ineligible(voucherId, reason.name());
            }
            throw refused;
        }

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
        if (buyNow == null) {
            cart.remove(buyer, items.stream().map(CheckoutItem::cartItemId).toList(), checkedOutShops);
        }
        events.placed(placed);
        log.info("Checkout {} placed by User {} with {} Orders", checkout.getId(), buyer.value(), placed.size());
        return CheckoutView.of(checkout, placed, payment);
    }

    /** An applied voucher on a Shop being checked out, or the Platform voucher, that no longer qualifies refuses it. */
    private static void requireEligible(CheckoutCart read, Set<ShopId> checkedOutShops) {
        read.shopVouchers().forEach((shop, voucher) -> {
            if (checkedOutShops.contains(shop) && !voucher.applicable()) {
                throw ineligible(voucher.voucherId(), Objects.requireNonNull(voucher.reason()));
            }
        });
        Applied platform = read.platform();
        if (platform != null && !platform.applicable()) {
            throw ineligible(platform.voucherId(), Objects.requireNonNull(platform.reason()));
        }
    }

    private static DomainException ineligible(UUID voucherId, String reason) {
        return new DomainException(
                OrderErrorCode.ORDER_VOUCHER_INELIGIBLE,
                OrderErrorCode.ORDER_VOUCHER_INELIGIBLE.description(),
                Map.of(),
                Map.of("voucherId", voucherId, "reason", reason));
    }
}
