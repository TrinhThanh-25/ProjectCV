package com.trinhthanh.marketplace.promotion.internal.service;

import com.trinhthanh.marketplace.identity.id.UserId;
import com.trinhthanh.marketplace.platform.api.NamedLimitApi;
import com.trinhthanh.marketplace.platform.api.RateLimitApi;
import com.trinhthanh.marketplace.promotion.exception.PromotionErrorCode;
import com.trinhthanh.marketplace.promotion.internal.entity.Voucher;
import com.trinhthanh.marketplace.promotion.internal.repository.VoucherRepository;
import com.trinhthanh.marketplace.shared.error.DomainException;
import com.trinhthanh.marketplace.shared.error.ResourceNotFoundException;
import com.trinhthanh.marketplace.shared.uuid.UuidV7;
import java.time.Clock;
import java.time.Instant;
import java.util.Locale;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/**
 * Claims a code-only Platform voucher. The Claim is {@code ON CONFLICT DO NOTHING}, so a repeat and a race both leave
 * one row. The entered code is never logged (security.md).
 */
@Service
public class VoucherClaimService {

    private static final String CLAIM_LIMIT = "voucher-claim-user";

    private final VoucherRepository vouchers;
    private final Clock clock;
    private final NamedLimitApi claimLimit;

    VoucherClaimService(VoucherRepository vouchers, Clock clock, RateLimitApi rateLimits) {
        this.vouchers = vouchers;
        this.clock = clock;
        this.claimLimit = rateLimits.limit(CLAIM_LIMIT);
    }

    /** What a Claim answered: the voucher, and whether this call made the Claim. */
    public record Claimed(VoucherView voucher, boolean created) {}

    /**
     * The attempt counts toward the limit whatever its outcome. A wrong code, a shop code and a global code all answer
     * the same 404, so a guesser learns nothing.
     */
    @Transactional
    public Claimed claim(UserId user, String enteredCode) {
        claimLimit.take(user.value().toString());
        Instant now = clock.instant();
        Voucher v = vouchers.findCodeOnly(enteredCode.strip().toUpperCase(Locale.ROOT))
                .orElseThrow(() -> new ResourceNotFoundException(PromotionErrorCode.PROMOTION_VOUCHER_NOT_FOUND));
        VoucherView view = VoucherView.from(v, now);
        if (view.status() == VoucherStatus.EXPIRED || view.status() == VoucherStatus.DEACTIVATED) {
            throw new DomainException(PromotionErrorCode.PROMOTION_VOUCHER_NOT_ACTIVE);
        }
        boolean created = vouchers.claimIfAbsent(UuidV7.at(now), v.getId(), user.value(), now) == 1;
        return new Claimed(view, created);
    }
}
