package com.trinhthanh.marketplace.shared.paging;

/**
 * The page size rules of api.md: default 20, maximum 100. Controllers enforce the bounds with Bean Validation
 * ({@code VALIDATION_FAILED}); the request records re-check them as a backstop and throw
 * {@link IllegalArgumentException}, which is a bug if it ever reaches the advice.
 */
public final class PageSize {

    public static final int DEFAULT = 20;
    public static final int MAX = 100;

    private PageSize() {}

    static int requireValid(int size) {
        if (size < 1 || size > MAX) {
            throw new IllegalArgumentException("size must be between 1 and " + MAX + ": " + size);
        }
        return size;
    }
}
