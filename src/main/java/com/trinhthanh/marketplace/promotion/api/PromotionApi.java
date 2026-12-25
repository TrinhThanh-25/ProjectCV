package com.trinhthanh.marketplace.promotion.api;

import com.trinhthanh.marketplace.identity.id.UserId;
import com.trinhthanh.marketplace.shared.money.Money;
import com.trinhthanh.marketplace.shop.id.ShopId;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import org.jspecify.annotations.Nullable;

/** What other modules may ask of {@code promotion} synchronously. Only {@link #redeem} writes, and it joins the caller's transaction. */
public interface PromotionApi {

    /**
     * What the Buyer's vouchers would save on this basket, with the Platform discount share per Shop: the one answer
     * {@code GET /me/cart} and checkout both use. A fixed number of queries, whatever the size of the basket.
     */
    Quote quote(UserId buyer, Basket basket);

    /**
     * The scope half of {@link #checkApplicable}: with a Shop, the Voucher must be that Shop's Shop voucher; without
     * one, a Platform voucher. Takes no lock.
     *
     * @throws com.trinhthanh.marketplace.shared.error.ResourceNotFoundException with {@code PROMOTION_VOUCHER_NOT_FOUND}
     *     when the Voucher is unknown or is not of that scope
     */
    void requireOfScope(UUID voucherId, @Nullable ShopId shopId);

    /**
     * The check an apply endpoint runs.
     *
     * @throws com.trinhthanh.marketplace.shared.error.ResourceNotFoundException with {@code PROMOTION_VOUCHER_NOT_FOUND}
     *     when the Voucher is unknown or is not of the target's scope
     * @throws com.trinhthanh.marketplace.shared.error.DomainException with the {@code PROMOTION_*} code that says why
     *     the Voucher cannot be used on the target
     */
    void checkApplicable(UserId buyer, UUID voucherId, Target target);

    /**
     * Splits a Platform discount over the Orders of one Checkout, proportional to what each can take (its merchandise
     * less its shop discount), rounded down, with the remainder given one dong at a time in Order ID order and never
     * above a cap. A pure function: it reads and locks nothing.
     */
    Map<UUID, Money> splitPlatformDiscount(Money discount, Map<UUID, Money> capsByOrder);

    /**
     * Redeems each Voucher for the Buyer in the caller's transaction, the Platform voucher first and then the Shop
     * vouchers by ID, so every writer of voucher rows locks them in one order. Each takes one use with a guarded
     * UPDATE, then records the Redemption. Fails without a transaction.
     *
     * @throws com.trinhthanh.marketplace.shared.error.DomainException with the {@code PROMOTION_*} code that says why (not
     *     active, no use left, already redeemed by the Buyer) and the refused Voucher in its {@code voucherId} property
     */
    void redeem(UserId buyer, UUID checkoutId, List<Redemption> redemptions);

    /**
     * Frees the Order's Shop voucher in the caller's transaction: deletes the Redemption, then gives the use back with
     * a guarded decrement. A no-op when the Order has no Redemption. Fails without a transaction.
     */
    void releaseShop(UUID orderId);

    /** As {@link #releaseShop}, for the Checkout's Platform voucher. The caller decides that every Order is cancelled. */
    void releasePlatform(UUID checkoutId);
}
