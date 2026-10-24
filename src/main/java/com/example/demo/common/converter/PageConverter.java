package com.example.demo.common.converter;

import com.example.demo.common.response.PageResponse;
import java.util.List;
import org.springframework.data.domain.Page;

public final class PageConverter {

    private PageConverter() {}

    public static <T> PageResponse<T> toResponse(Page<T> page) {
        return toResponse(page, page.getContent());
    }

    public static <T> PageResponse<T> toResponse(Page<?> page, List<T> content) {
        return new PageResponse<>(
            List.copyOf(content), page.getNumber(), page.getSize(), page.getTotalElements(),
            page.getTotalPages(), page.isFirst(), page.isLast()
        );
    }
}
