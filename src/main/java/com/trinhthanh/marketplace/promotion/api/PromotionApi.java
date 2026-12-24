package com.trinhthanh.marketplace.promotion.api;

import com.trinhthanh.marketplace.identity.id.UserId;
import java.util.UUID;

/** What other modules may ask of {@code promotion} synchronously. Both methods are reads and take no lock. */
public interface PromotionApi {

    /**
     * What the Buyer's vouchers would save on this basket, with the Platform discount share per Shop: the one answer
     * {@code GET /me/cart} and checkout both use. A fixed number of queries, whatever the size of the basket.
     */
    Quote quote(UserId buyer, Basket basket);

    /**
     * The check an apply endpoint runs.
     *
     * @throws com.trinhthanh.marketplace.shared.error.ResourceNotFoundException with {@code PROMOTION_VOUCHER_NOT_FOUND}
     *     when the Voucher is unknown or is not of the target's scope
     * @throws com.trinhthanh.marketplace.shared.error.DomainException with the {@code PROMOTION_*} code that says why
     *     the Voucher cannot be used on the target
     */
    void checkApplicable(UserId buyer, UUID voucherId, Target target);
}
