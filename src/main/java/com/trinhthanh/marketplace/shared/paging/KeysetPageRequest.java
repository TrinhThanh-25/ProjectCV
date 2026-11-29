package com.trinhthanh.marketplace.shared.paging;

import org.jspecify.annotations.Nullable;

/** A keyset page request for buyer feeds: {@code ?cursor=...&size=20}. The cursor is opaque; a blank one means the first page. */
public record KeysetPageRequest(@Nullable String cursor, int size) {

    public KeysetPageRequest {
        if (cursor != null && cursor.isBlank()) {
            cursor = null;
        }
        PageSize.requireValid(size);
    }

    /** Applies the default size (20) to an absent query parameter. */
    public static KeysetPageRequest of(@Nullable String cursor, @Nullable Integer size) {
        return new KeysetPageRequest(cursor, size == null ? PageSize.DEFAULT : size);
    }
}
