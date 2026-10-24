package com.example.demo.testdata.common;

import com.example.demo.common.response.PageResponse;
import java.util.List;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.domain.PageImpl;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Sort;

public final class PaginationTestData {

    private PaginationTestData() {}

    public static Pageable pageable() {
        return PageRequest.of(0, 20, Sort.by(Sort.Direction.DESC, "id"));
    }

    public static Pageable pageable(String property) {
        return PageRequest.of(0, 20, Sort.by(Sort.Direction.DESC, property).and(Sort.by("id")));
    }

    public static <T> Page<T> page(List<T> content) {
        return new PageImpl<>(content, pageable(), content.size());
    }

    public static <T> PageResponse<T> pageResponse(List<T> content) {
        return new PageResponse<>(content, 0, 20, content.size(), content.isEmpty() ? 0 : 1, true, true);
    }
}
