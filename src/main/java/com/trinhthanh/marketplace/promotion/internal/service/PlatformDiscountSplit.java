package com.trinhthanh.marketplace.promotion.internal.service;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.util.Comparator;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.UUID;

/**
 * Splits a Platform discount over the Orders that share it (CONTEXT.md: Platform discount share): proportional to each
 * cap, rounded down, with the remainder given one dong at a time in key order and never above a cap (vouchers NFR 6).
 */
final class PlatformDiscountSplit {

    private PlatformDiscountSplit() {}

    /** An Order's key and the most it can take: its merchandise minus its shop discount. */
    record Slot(UUID key, BigDecimal cap) {}

    /**
     * The share of each slot, in key order. {@code discount} is at most the sum of the caps, because the voucher's
     * discount is capped by the base they add up to.
     */
    static Map<UUID, BigDecimal> split(BigDecimal discount, List<Slot> slots) {
        List<Slot> ordered =
                slots.stream().sorted(Comparator.comparing(Slot::key)).toList();
        BigDecimal total = ordered.stream().map(Slot::cap).reduce(BigDecimal.ZERO, BigDecimal::add);
        Map<UUID, BigDecimal> shares = new LinkedHashMap<>();
        BigDecimal given = BigDecimal.ZERO;
        for (Slot slot : ordered) {
            BigDecimal share = total.signum() == 0
                    ? BigDecimal.ZERO
                    : discount.multiply(slot.cap()).divide(total, 0, RoundingMode.DOWN);
            shares.put(slot.key(), share);
            given = given.add(share);
        }
        BigDecimal remainder = discount.subtract(given);
        boolean moved = true;
        while (remainder.signum() > 0 && moved) {
            moved = false;
            for (Slot slot : ordered) {
                if (remainder.signum() > 0
                        && Objects.requireNonNull(shares.get(slot.key())).compareTo(slot.cap()) < 0) {
                    shares.merge(slot.key(), BigDecimal.ONE, BigDecimal::add);
                    remainder = remainder.subtract(BigDecimal.ONE);
                    moved = true;
                }
            }
        }
        return shares;
    }
}
