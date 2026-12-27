/**
 * Vouchers: Platform vouchers an Admin issues (global or code-only), Shop vouchers, their public lists, the voucher wallet,
 * Claims and Redemptions. Owns the tables {@code vouchers} and {@code voucher_claims}. Depends on {@code shared}; on {@code platform::api}
 * (the optional {@code Idempotency-Key} of a create, and rate limits for Claim); on {@code shop::api} and
 * {@code shop::id} (the Seller's Shop) and on {@code identity::api} and {@code identity::id} (the caller). Exposes {@code promotion::api} ({@code PromotionApi}),
 * which the Cart asks to quote and check vouchers. It depends on neither {@code cart} nor {@code order}.
 */
@NullMarked
@ApplicationModule(
        id = "promotion",
        displayName = "Promotion",
        allowedDependencies = {"shared", "platform::api", "shop::api", "shop::id", "identity::api", "identity::id"})
package com.trinhthanh.marketplace.promotion;

import org.jspecify.annotations.NullMarked;
import org.springframework.modulith.ApplicationModule;
