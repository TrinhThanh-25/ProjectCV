package com.trinhthanh.marketplace.promotion.internal.service;

import com.trinhthanh.marketplace.identity.id.UserId;
import com.trinhthanh.marketplace.promotion.api.Basket;
import com.trinhthanh.marketplace.promotion.api.Basket.ShopBasket;
import com.trinhthanh.marketplace.promotion.api.PromotionApi;
import com.trinhthanh.marketplace.promotion.api.Quote;
import com.trinhthanh.marketplace.promotion.api.Quote.Applied;
import com.trinhthanh.marketplace.promotion.api.Quote.Offer;
import com.trinhthanh.marketplace.promotion.api.Quote.ShopQuote;
import com.trinhthanh.marketplace.promotion.api.Redemption;
import com.trinhthanh.marketplace.promotion.api.Target;
import com.trinhthanh.marketplace.promotion.exception.PromotionErrorCode;
import com.trinhthanh.marketplace.promotion.internal.entity.Voucher;
import com.trinhthanh.marketplace.promotion.internal.entity.enums.VoucherKind;
import com.trinhthanh.marketplace.promotion.internal.repository.VoucherRepository;
import com.trinhthanh.marketplace.shared.error.DomainException;
import com.trinhthanh.marketplace.shared.error.ResourceNotFoundException;
import com.trinhthanh.marketplace.shared.money.Money;
import com.trinhthanh.marketplace.shop.id.ShopId;
import java.math.BigDecimal;
import java.time.Clock;
import java.time.Instant;
import java.util.ArrayList;
import java.util.Currency;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Set;
import java.util.UUID;
import java.util.function.Function;
import java.util.stream.Collectors;
import org.jspecify.annotations.Nullable;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/**
 * Prices a basket against Vouchers. The Cart page and checkout both use {@link #quote}, so what the Buyer is shown
 * and what the Order takes cannot drift apart. It reads in four queries plus at most one more, whatever the size of
 * the basket, and locks nothing.
 */
@Service
public class VoucherQuoteService implements PromotionApi {

    /** Reason of an applied Voucher on a Shop none of whose items is selected. Only a reason, never an error code. */
    static final String NO_SELECTED_ITEMS = "NO_SELECTED_ITEMS";

    private final VoucherRepository vouchers;
    private final VoucherRedemptionService redemptions;
    private final Clock clock;

    VoucherQuoteService(VoucherRepository vouchers, VoucherRedemptionService redemptions, Clock clock) {
        this.vouchers = vouchers;
        this.redemptions = redemptions;
        this.clock = clock;
    }

    @Override
    public void releaseShop(UUID orderId) {
        redemptions.releaseShop(orderId);
    }

    @Override
    public void releasePlatform(UUID checkoutId) {
        redemptions.releasePlatform(checkoutId);
    }

    @Override
    public void redeem(UserId buyer, UUID checkoutId, List<Redemption> toRedeem) {
        redemptions.redeem(buyer, checkoutId, toRedeem);
    }

    @Override
    public Map<UUID, Money> splitPlatformDiscount(Money discount, Map<UUID, Money> capsByOrder) {
        Map<UUID, BigDecimal> shares = PlatformDiscountSplit.split(
                discount.amount(),
                capsByOrder.entrySet().stream()
                        .map(e -> new PlatformDiscountSplit.Slot(
                                e.getKey(), e.getValue().amount()))
                        .toList());
        Map<UUID, Money> result = new HashMap<>();
        shares.forEach((order, share) -> result.put(order, new Money(share, discount.currency())));
        return result;
    }

    @Override
    @Transactional(readOnly = true)
    public Quote quote(UserId buyer, Basket basket) {
        Instant now = clock.instant();
        Set<UUID> appliedIds = new HashSet<>();
        basket.shops().stream()
                .map(ShopBasket::voucherId)
                .filter(Objects::nonNull)
                .forEach(appliedIds::add);
        if (basket.platformVoucherId() != null) {
            appliedIds.add(basket.platformVoucherId());
        }
        Map<UUID, Voucher> applied = appliedIds.isEmpty()
                ? Map.of()
                : vouchers.findAllById(appliedIds).stream()
                        .collect(Collectors.toMap(Voucher::getId, Function.identity()));
        Map<UUID, List<Voucher>> activeByShop = basket.shops().isEmpty()
                ? Map.of()
                : vouchers
                        .activeOfShops(
                                basket.shops().stream()
                                        .map(s -> s.shopId().value())
                                        .toList(),
                                now)
                        .stream()
                        .collect(Collectors.groupingBy(v -> Objects.requireNonNull(v.getShopId())));

        Set<UUID> toCheck = new HashSet<>(appliedIds);
        activeByShop.values().forEach(list -> list.forEach(v -> toCheck.add(v.getId())));
        Set<UUID> redeemed =
                toCheck.isEmpty() ? Set.of() : new HashSet<>(vouchers.redeemedAmong(buyer.value(), toCheck));

        Currency currency = Money.VND;
        BigDecimal shopDiscountTotal = BigDecimal.ZERO;
        BigDecimal base = BigDecimal.ZERO;
        List<ShopQuote> shops = new ArrayList<>();
        List<BigDecimal> remaining = new ArrayList<>();
        for (ShopBasket shop : basket.shops()) {
            BigDecimal merchandise = shop.merchandise().amount();
            @Nullable Voucher voucher = shop.voucherId() == null ? null : applied.get(shop.voucherId());
            Applied shopApplied = voucher == null
                    ? null
                    : applied(voucher, merchandise, shopReason(voucher, now, merchandise, redeemed), currency);
            BigDecimal discount = shopApplied != null && shopApplied.applicable()
                    ? shopApplied.savings().amount()
                    : BigDecimal.ZERO;
            List<Offer> offers = activeByShop.getOrDefault(shop.shopId().value(), List.of()).stream()
                    .map(v -> offer(v, merchandise, shopReason(v, now, merchandise, redeemed), currency))
                    .toList();
            shops.add(new ShopQuote(shop.shopId(), shopApplied, offers, Money.zero(currency)));
            shopDiscountTotal = shopDiscountTotal.add(discount);
            remaining.add(merchandise.subtract(discount));
            base = base.add(merchandise.subtract(discount));
        }

        @Nullable Voucher platformVoucher = basket.platformVoucherId() == null ? null : applied.get(basket.platformVoucherId());
        @Nullable Applied platform = null;
        if (platformVoucher != null) {
            @Nullable PromotionErrorCode held = heldReason(buyer, platformVoucher);
            platform = applied(
                    platformVoucher,
                    base,
                    held != null ? held.name() : reasonOf(platformVoucher, now, base, redeemed),
                    currency);
        }
        BigDecimal platformDiscount =
                platform != null && platform.applicable() ? platform.savings().amount() : BigDecimal.ZERO;
        List<PlatformDiscountSplit.Slot> slots = new ArrayList<>();
        for (int i = 0; i < shops.size(); i++) {
            slots.add(new PlatformDiscountSplit.Slot(shops.get(i).shopId().value(), remaining.get(i)));
        }
        Map<UUID, BigDecimal> shares = PlatformDiscountSplit.split(platformDiscount, slots);
        List<ShopQuote> withShares = shops.stream()
                .map(s -> new ShopQuote(
                        s.shopId(),
                        s.applied(),
                        s.offers(),
                        new Money(Objects.requireNonNull(shares.get(s.shopId().value())), currency)))
                .toList();
        BigDecimal walletBase = base;
        List<Offer> wallet = vouchers.wallet(buyer.value(), now).stream()
                .map(v -> offer(v, walletBase, reasonOf(v, now, walletBase, Set.of()), currency))
                .toList();
        return new Quote(
                withShares,
                platform,
                wallet,
                new Money(shopDiscountTotal, currency),
                new Money(platformDiscount, currency));
    }

    @Override
    @Transactional(readOnly = true)
    public void requireOfScope(UUID voucherId, @Nullable ShopId shopId) {
        ofScope(voucherId, shopId);
    }

    private Voucher ofScope(UUID voucherId, @Nullable ShopId shop) {
        Voucher voucher = vouchers.findById(voucherId)
                .orElseThrow(() -> new ResourceNotFoundException(PromotionErrorCode.PROMOTION_VOUCHER_NOT_FOUND));
        boolean ofScope = shop == null
                ? voucher.getKind() == VoucherKind.PLATFORM
                : voucher.getKind() == VoucherKind.SHOP && shop.value().equals(voucher.getShopId());
        if (!ofScope) {
            throw new ResourceNotFoundException(PromotionErrorCode.PROMOTION_VOUCHER_NOT_FOUND);
        }
        return voucher;
    }

    @Override
    @Transactional(readOnly = true)
    public void checkApplicable(UserId buyer, UUID voucherId, Target target) {
        @Nullable ShopId shop = target.shopId();
        Voucher voucher = ofScope(voucherId, shop);
        @Nullable PromotionErrorCode reason = shop == null ? heldReason(buyer, voucher) : null;
        if (reason == null) {
            String other = reasonOf(
                    voucher,
                    clock.instant(),
                    target.base().amount(),
                    Set.copyOf(vouchers.redeemedAmong(buyer.value(), List.of(voucherId))));
            reason = other == null ? null : PromotionErrorCode.valueOf(other);
        }
        if (reason != null) {
            throw new DomainException(reason);
        }
    }

    /** A Platform voucher the Buyer does not hold is {@code NOT_IN_WALLET}; null for a Shop voucher or a held one. */
    private @Nullable PromotionErrorCode heldReason(UserId buyer, Voucher voucher) {
        return voucher.getKind() == VoucherKind.PLATFORM && !vouchers.heldBy(buyer.value(), voucher.getId())
                ? PromotionErrorCode.PROMOTION_VOUCHER_NOT_IN_WALLET
                : null;
    }

    /** A Shop's voucher on the Shop's merchandise: with nothing selected, that is the reason a Buyer can fix. */
    private static @Nullable String shopReason(
            Voucher voucher, Instant now, BigDecimal merchandise, Set<UUID> redeemed) {
        String reason = reasonOf(voucher, now, merchandise, redeemed);
        boolean fixable = reason == null
                || PromotionErrorCode.PROMOTION_MIN_SPEND_NOT_MET.name().equals(reason);
        return fixable && merchandise.signum() <= 0 ? NO_SELECTED_ITEMS : reason;
    }

    /**
     * Why the Voucher cannot be used on this base, in the order the Buyer can fix them least; null when it can.
     * {@code redeemed} holds the Vouchers the Buyer has already used.
     */
    private static @Nullable String reasonOf(Voucher v, Instant now, BigDecimal base, Set<UUID> redeemed) {
        if (v.isDeactivated() || now.isBefore(v.getValidFrom()) || !now.isBefore(v.getValidUntil())) {
            return PromotionErrorCode.PROMOTION_VOUCHER_NOT_ACTIVE.name();
        }
        if (redeemed.contains(v.getId())) {
            return PromotionErrorCode.PROMOTION_ALREADY_REDEEMED.name();
        }
        @Nullable Integer limit = v.getUsageLimit();
        if (limit != null && v.getUsedCount() >= limit) {
            return PromotionErrorCode.PROMOTION_USAGE_EXHAUSTED.name();
        }
        return base.compareTo(v.getMinSpend()) < 0 ? PromotionErrorCode.PROMOTION_MIN_SPEND_NOT_MET.name() : null;
    }

    private static Money savings(Voucher v, @Nullable String reason, BigDecimal base, Currency currency) {
        if (reason != null) {
            return Money.zero(currency);
        }
        return new Money(
                VoucherDiscount.of(
                        v.getDiscountType(), v.getDiscountValue(), v.getMinSpend(), v.getMaxDiscount(), base),
                currency);
    }

    private static Applied applied(Voucher v, BigDecimal base, @Nullable String reason, Currency currency) {
        return new Applied(
                v.getId(), v.getCode(), v.getTitle(), reason == null, reason, savings(v, reason, base, currency));
    }

    private static Offer offer(Voucher v, BigDecimal base, @Nullable String reason, Currency currency) {
        return new Offer(v.getId(), v.getCode(), v.getTitle(), reason, savings(v, reason, base, currency));
    }
}
