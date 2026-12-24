/**
 * How Orders are paid: one Payment per Checkout with one line per Order (ADR-0003, ADR-0004). Cash on delivery only for
 * now; the MoMo method, Payment attempts and Refunds come with {@code momo-payment}. Owns the tables {@code payments}
 * and {@code payment_lines}. Serves no endpoint: {@code order} calls {@code payment::api} inside its own transactions.
 * Depends on {@code shared} only.
 */
@NullMarked
@ApplicationModule(
        id = "payment",
        displayName = "Payment",
        allowedDependencies = {"shared"})
package com.trinhthanh.marketplace.payment;

import org.jspecify.annotations.NullMarked;
import org.springframework.modulith.ApplicationModule;
