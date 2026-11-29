package com.trinhthanh.marketplace.shared.paging;

import org.jspecify.annotations.Nullable;

/** An offset page request for back-office lists: {@code ?page=0&size=20}. */
public record OffsetPageRequest(int page, int size) {

    public OffsetPageRequest {
        if (page < 0) {
            throw new IllegalArgumentException("page must not be negative: " + page);
        }
        PageSize.requireValid(size);
    }

    /** Applies the defaults (page 0, size 20) to absent query parameters. */
    public static OffsetPageRequest of(@Nullable Integer page, @Nullable Integer size) {
        return new OffsetPageRequest(page == null ? 0 : page, size == null ? PageSize.DEFAULT : size);
    }

    public long offset() {
        return (long) page * size;
    }
}
