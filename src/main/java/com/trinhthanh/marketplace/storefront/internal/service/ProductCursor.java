package com.trinhthanh.marketplace.storefront.internal.service;

import java.math.BigDecimal;
import java.nio.charset.StandardCharsets;
import java.time.Instant;
import java.time.format.DateTimeParseException;
import java.util.Base64;
import java.util.UUID;

/**
 * Where the next page of the Product list starts: the last card's sort key and ID. On the wire it is the Base64URL of
 * {@code sort|key|id}; the key is the first publication time for {@code newest}, {@code rating/time} for {@code ratingDesc} (rating
 * {@code -} for an unrated Product) and the minimum price otherwise.
 */
public record ProductCursor(ProductSort sort, String key, UUID id) {

    public String encode() {
        String raw = sort.parameter() + "|" + key + "|" + id;
        return Base64.getUrlEncoder().withoutPadding().encodeToString(raw.getBytes(StandardCharsets.UTF_8));
    }

    /** Reads a cursor of this sort; throws {@link IllegalArgumentException} if the text is not one, or is of another sort. */
    public static ProductCursor decode(String cursor, ProductSort expected) {
        String raw = new String(Base64.getUrlDecoder().decode(cursor), StandardCharsets.UTF_8);
        String[] parts = raw.split("\\|", -1);
        if (parts.length != 3 || !parts[0].equals(expected.parameter())) {
            throw new IllegalArgumentException("Not a cursor of this sort");
        }
        if (expected == ProductSort.NEWEST) {
            try {
                Instant.parse(parts[1]);
            } catch (DateTimeParseException e) {
                throw new IllegalArgumentException("Not a time", e);
            }
        } else if (expected == ProductSort.RATING_DESC) {
            String[] key = parts[1].split("/", -1);
            if (key.length != 2) {
                throw new IllegalArgumentException("Not a rating key");
            }
            if (!key[0].equals("-")) {
                new BigDecimal(key[0]);
            }
            try {
                Instant.parse(key[1]);
            } catch (DateTimeParseException e) {
                throw new IllegalArgumentException("Not a time", e);
            }
        } else {
            new BigDecimal(parts[1]);
        }
        return new ProductCursor(expected, parts[1], UUID.fromString(parts[2]));
    }
}
