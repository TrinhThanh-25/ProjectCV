package com.trinhthanh.marketplace.promotion.internal.web.admin.request;

import com.trinhthanh.marketplace.shared.money.Money;
import java.time.Instant;
import org.jspecify.annotations.Nullable;

/** The checks the create and edit bodies share (spec NFR 5). Each is true when the field is absent: {@code @NotNull} reports that. */
public final class VoucherTerms {

    private VoucherTerms() {}

    public static boolean valueFits(@Nullable String type, @Nullable Long value) {
        return !"PERCENTAGE".equals(type) || value == null || value <= 100;
    }

    public static boolean vnd(@Nullable Money money, boolean mayBeZero) {
        return money == null
                || (money.currency().equals(Money.VND)
                        && (mayBeZero
                                ? money.amount().signum() >= 0
                                : money.amount().signum() > 0));
    }

    public static boolean windowIsOrdered(@Nullable Instant from, @Nullable Instant until) {
        return from == null || until == null || until.isAfter(from);
    }
}
