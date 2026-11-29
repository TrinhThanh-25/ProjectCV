package com.trinhthanh.marketplace.shared.paging;

import java.util.List;
import java.util.function.Function;
import org.jspecify.annotations.Nullable;

/** A keyset page: {@code content} plus {@code nextCursor}, which is {@code null} on the last page. */
public record KeysetPage<T>(List<T> content, @Nullable String nextCursor) {

    public KeysetPage {
        content = List.copyOf(content);
    }

    public <R> KeysetPage<R> map(Function<? super T, ? extends R> mapper) {
        return new KeysetPage<>(content.stream().<R>map(mapper).toList(), nextCursor);
    }
}
