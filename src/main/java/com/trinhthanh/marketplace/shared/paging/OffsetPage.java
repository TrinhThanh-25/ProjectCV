package com.trinhthanh.marketplace.shared.paging;

import java.util.List;
import java.util.function.Function;

/** An offset page: {@code content} plus {@code page { number, size, totalElements, totalPages }}. */
public record OffsetPage<T>(List<T> content, PageInfo page) {

    public OffsetPage {
        content = List.copyOf(content);
    }

    public static <T> OffsetPage<T> of(List<T> content, OffsetPageRequest request, long totalElements) {
        if (totalElements < 0) {
            throw new IllegalArgumentException("totalElements must not be negative: " + totalElements);
        }
        long totalPages = (totalElements + request.size() - 1) / request.size();
        return new OffsetPage<>(
                content, new PageInfo(request.page(), request.size(), totalElements, Math.toIntExact(totalPages)));
    }

    public <R> OffsetPage<R> map(Function<? super T, ? extends R> mapper) {
        return new OffsetPage<>(content.stream().<R>map(mapper).toList(), page);
    }

    public record PageInfo(int number, int size, long totalElements, int totalPages) {}
}
