package com.trinhthanh.marketplace.promotion.internal.service;

import static org.assertj.core.api.Assertions.assertThat;

import java.math.BigDecimal;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.UUID;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

/** The Platform discount share split (vouchers NFR 6). */
class PlatformDiscountSplitTest {

    private static final UUID A = new UUID(0, 1);
    private static final UUID B = new UUID(0, 2);
    private static final UUID C = new UUID(0, 3);

    private static BigDecimal d(long v) {
        return BigDecimal.valueOf(v);
    }

    private static PlatformDiscountSplit.Slot slot(UUID key, long cap) {
        return new PlatformDiscountSplit.Slot(key, d(cap));
    }

    private static BigDecimal share(Map<UUID, BigDecimal> shares, UUID key) {
        return Objects.requireNonNull(shares.get(key));
    }

    private static long sum(Map<UUID, BigDecimal> shares) {
        return shares.values().stream().mapToLong(BigDecimal::longValueExact).sum();
    }

    @Test
    @DisplayName("Shares are proportional to each cap")
    void proportional() {
        Map<UUID, BigDecimal> shares =
                PlatformDiscountSplit.split(d(30_000), List.of(slot(A, 100_000), slot(B, 200_000)));

        assertThat(share(shares, A)).isEqualByComparingTo("10000");
        assertThat(share(shares, B)).isEqualByComparingTo("20000");
    }

    @Test
    @DisplayName("The remainder goes one dong at a time in key order")
    void remainderInKeyOrder() {
        // 100 / 3 = 33 each, remainder 1 -> the lowest key
        Map<UUID, BigDecimal> shares =
                PlatformDiscountSplit.split(d(100), List.of(slot(C, 1_000), slot(A, 1_000), slot(B, 1_000)));

        assertThat(share(shares, A)).isEqualByComparingTo("34");
        assertThat(share(shares, B)).isEqualByComparingTo("33");
        assertThat(share(shares, C)).isEqualByComparingTo("33");
    }

    @Test
    @DisplayName("A remainder bigger than one cap spills to the next key, and no share exceeds its cap")
    void remainderBiggerThanOneCap() {
        // floors are 0, 0 and 6; the remaining 1 dong goes to A, whose cap of 1 then holds
        Map<UUID, BigDecimal> shares = PlatformDiscountSplit.split(d(7), List.of(slot(A, 1), slot(B, 1), slot(C, 100)));

        assertThat(sum(shares)).isEqualTo(7);
        assertThat(share(shares, A).longValueExact()).isLessThanOrEqualTo(1);
        assertThat(share(shares, B).longValueExact()).isLessThanOrEqualTo(1);
        assertThat(share(shares, C).longValueExact()).isLessThanOrEqualTo(100);
    }

    @Test
    @DisplayName("A discount equal to the sum of the caps fills every cap")
    void fullDiscount() {
        Map<UUID, BigDecimal> shares = PlatformDiscountSplit.split(d(3), List.of(slot(A, 1), slot(B, 1), slot(C, 1)));

        assertThat(shares.values()).allSatisfy(s -> assertThat(s).isEqualByComparingTo("1"));
    }

    @Test
    @DisplayName("No discount, or no caps, gives zero shares")
    void nothingToSplit() {
        assertThat(sum(PlatformDiscountSplit.split(d(0), List.of(slot(A, 100)))))
                .isZero();
        assertThat(PlatformDiscountSplit.split(d(0), List.of())).isEmpty();
    }
}
