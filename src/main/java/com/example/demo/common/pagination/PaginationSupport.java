package com.example.demo.common.pagination;

import com.example.demo.common.exception.BusinessValidationException;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Pageable;
import org.springframework.data.domain.Sort;
import org.springframework.util.MultiValueMap;

public final class PaginationSupport {

    private static final int MAX_PAGE_SIZE = 100;

    private PaginationSupport() {}

    /** Raw parameters prevent Spring's silent normalization from hiding invalid input. */
    public static Pageable prepare(
        Pageable pageable, Map<String, String> sortableFields, MultiValueMap<String, String> parameters
    ) {
        validateRange(parameters.getFirst("page"), 0, Integer.MAX_VALUE, "page");
        validateRange(parameters.getFirst("size"), 1, MAX_PAGE_SIZE, "size");
        for (String expression : parameters.getOrDefault("sort", List.of())) {
            String[] parts = expression.split(",", -1);
            if (expression.length() > 128 || expression.chars().anyMatch(Character::isWhitespace)
                || parts.length > 2 || !sortableFields.containsKey(parts[0])) {
                throw new BusinessValidationException("Unsupported sort expression: " + expression);
            }
            if (parts.length == 2 && Sort.Direction.fromOptionalString(parts[1]).isEmpty()) {
                throw new BusinessValidationException("Sort direction must be asc or desc");
            }
        }
        if (pageable.isUnpaged() || pageable.getPageSize() > MAX_PAGE_SIZE) {
            throw new BusinessValidationException("A page size between 1 and 100 is required");
        }
        List<Sort.Order> orders = new ArrayList<>();
        Set<String> properties = new HashSet<>();
        Sort requested = pageable.getSort().isSorted() ? pageable.getSort() : Sort.by(Sort.Direction.DESC, "id");
        for (Sort.Order order : requested) {
            String path = sortableFields.get(order.getProperty());
            if (path == null) {
                throw new BusinessValidationException("Unsupported sort field: " + order.getProperty());
            }
            if (properties.add(path)) {
                orders.add(new Sort.Order(order.getDirection(), path));
            }
        }
        if (!properties.contains("id")) {
            orders.add(properties.contains("firstPublishedAt") ? Sort.Order.desc("id") : Sort.Order.asc("id"));
        }
        return PageRequest.of(pageable.getPageNumber(), pageable.getPageSize(), Sort.by(orders));
    }

    private static void validateRange(String value, int minimum, int maximum, String name) {
        if (value == null) {
            return;
        }
        try {
            int number = Integer.parseInt(value);
            if (number >= minimum && number <= maximum) {
                return;
            }
        } catch (NumberFormatException exception) {
            // Reject malformed or overflowing input before repository access.
        }
        throw new BusinessValidationException("Invalid pagination parameter: " + name);
    }
}
