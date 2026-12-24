package com.trinhthanh.marketplace.promotion.internal.service;

import com.trinhthanh.marketplace.identity.id.UserId;
import com.trinhthanh.marketplace.promotion.api.Redemption;
import com.trinhthanh.marketplace.promotion.exception.PromotionErrorCode;
import com.trinhthanh.marketplace.promotion.internal.repository.VoucherRepository;
import com.trinhthanh.marketplace.shared.error.DomainException;
import com.trinhthanh.marketplace.shared.uuid.UuidV7;
import java.time.Clock;
import java.time.Instant;
import java.util.Comparator;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Propagation;
import org.springframework.transaction.annotation.Transactional;

/**
 * Redeems a Checkout's vouchers inside the checkout transaction (ADR-0007). Each takes one use with the guarded UPDATE
 * (ADR-0029) and then records the Redemption, whose unique pair is the once-per-Buyer rule. The Platform voucher goes
 * first and the Shop vouchers follow by ID, the one lock order of every writer of voucher rows (concurrency.md).
 */
@Service
class VoucherRedemptionService {

    private static final Logger log = LoggerFactory.getLogger(VoucherRedemptionService.class);

    private final VoucherRepository vouchers;
    private final Clock clock;

    VoucherRedemptionService(VoucherRepository vouchers, Clock clock) {
        this.vouchers = vouchers;
        this.clock = clock;
    }

    @Transactional(propagation = Propagation.MANDATORY)
    void redeem(UserId buyer, UUID checkoutId, List<Redemption> redemptions) {
        Instant now = clock.instant();
        List<Redemption> inLockOrder = redemptions.stream()
                .sorted(Comparator.comparing((Redemption r) -> r.orderId() != null)
                        .thenComparing(Redemption::voucherId))
                .toList();
        for (Redemption r : inLockOrder) {
            if (vouchers.takeUse(r.voucherId(), now) == 0) {
                throw refused(
                        r.voucherId(),
                        vouchers.isExhausted(r.voucherId())
                                ? PromotionErrorCode.PROMOTION_USAGE_EXHAUSTED
                                : PromotionErrorCode.PROMOTION_VOUCHER_NOT_ACTIVE);
            }
            if (vouchers.redeemIfAbsent(
                            UuidV7.at(now),
                            r.voucherId(),
                            buyer.value(),
                            checkoutId,
                            r.orderId(),
                            r.discount().amount(),
                            r.discount().currency().getCurrencyCode(),
                            now)
                    == 0) {
                throw refused(r.voucherId(), PromotionErrorCode.PROMOTION_ALREADY_REDEEMED);
            }
            log.info("Voucher {} redeemed by User {} in Checkout {}", r.voucherId(), buyer.value(), checkoutId);
        }
    }

    @Transactional(propagation = Propagation.MANDATORY)
    void releaseShop(UUID orderId) {
        for (UUID id : vouchers.releaseShopUse(orderId)) {
            log.info("Voucher {} released by Order {}: cancelled", id, orderId);
        }
    }

    @Transactional(propagation = Propagation.MANDATORY)
    void releasePlatform(UUID checkoutId) {
        for (UUID id : vouchers.releasePlatformUse(checkoutId)) {
            log.info("Voucher {} released by Checkout {}: every Order cancelled", id, checkoutId);
        }
    }

    /** The refusal names the Voucher in its {@code voucherId} property, so checkout can tell the Buyer which one. */
    private static DomainException refused(UUID voucherId, PromotionErrorCode reason) {
        return new DomainException(reason, reason.description(), Map.of(), Map.of("voucherId", voucherId));
    }
}
