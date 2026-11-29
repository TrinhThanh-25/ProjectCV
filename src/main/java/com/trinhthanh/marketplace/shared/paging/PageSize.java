package com.trinhthanh.marketplace.shared.paging;

import org.jspecify.annotations.Nullable;

/** The page size rules of api.md: default 20, maximum 100. */
public final class PageSize {

    public static final int DEFAULT = 20;
    public static final int MAX = 100;

    private PageSize() {}

    static int resolve(@Nullable Integer requested) {
        int size = requested == null ? DEFAULT : requested;
        if (size < 1 || size > MAX) {
            throw new IllegalArgumentException("size must be between 1 and " + MAX + ": " + size);
        }
        return size;
    }
}
