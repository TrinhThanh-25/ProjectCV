package com.trinhthanh.marketplace.promotion.internal.service;

import java.nio.charset.StandardCharsets;
import java.time.Instant;
import java.time.format.DateTimeParseException;
import java.util.Base64;
import java.util.UUID;

/** Where the next page of a public voucher list starts: the last row's end time and ID. On the wire it is the Base64URL of {@code until|id}. */
public record VoucherCursor(Instant until, UUID id) {

    /** Stands for "before the first row" on the first page. */
    static final VoucherCursor START = new VoucherCursor(Instant.EPOCH, new UUID(0, 0));

    public String encode() {
        String raw = until + "|" + id;
        return Base64.getUrlEncoder().withoutPadding().encodeToString(raw.getBytes(StandardCharsets.UTF_8));
    }

    /** Reads a cursor; throws {@link IllegalArgumentException} if the text is not one. */
    public static VoucherCursor decode(String cursor) {
        String[] parts = new String(Base64.getUrlDecoder().decode(cursor), StandardCharsets.UTF_8).split("\\|", -1);
        if (parts.length != 2) {
            throw new IllegalArgumentException("Not a cursor");
        }
        try {
            return new VoucherCursor(Instant.parse(parts[0]), UUID.fromString(parts[1]));
        } catch (DateTimeParseException e) {
            throw new IllegalArgumentException("Not a time", e);
        }
    }
}
