/**
 * Vouchers: Platform vouchers an Admin issues (global or code-only), Shop vouchers, their public lists, the voucher wallet,
 * Claims and Redemptions. Owns the table {@code vouchers}. Depends on {@code shared}; on {@code platform::api}
 * (the optional {@code Idempotency-Key} of a create, and rate limits for Claim); on {@code shop::api} and
 * {@code shop::id} (the Seller's Shop) and on {@code identity::api} and {@code identity::id} (the caller). It depends
 * on neither {@code cart} nor {@code order}.
 */
@NullMarked
@ApplicationModule(
        id = "promotion",
        displayName = "Promotion",
        allowedDependencies = {"shared", "platform::api", "shop::api", "shop::id", "identity::api", "identity::id"})
package com.trinhthanh.marketplace.promotion;

import org.jspecify.annotations.NullMarked;
import org.springframework.modulith.ApplicationModule;
