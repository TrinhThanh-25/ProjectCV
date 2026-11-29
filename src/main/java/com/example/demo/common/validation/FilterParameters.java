package com.example.demo.common.validation;

import com.example.demo.common.exception.BusinessValidationException;

import org.springframework.util.MultiValueMap;

import java.time.*;
import java.util.*;

public final class FilterParameters {
    private FilterParameters() {}

    public static void validate(
            MultiValueMap<String, String> p, Set<String> allowed, Set<String> multiple) {
        p.forEach(
                (k, v) -> {
                    if (!allowed.contains(k)) fail("Unknown parameter: " + k);
                    if (!multiple.contains(k) && v.size() != 1) fail("Repeated parameter: " + k);
                    if (Set.of("inStock", "hasImages", "hasComment", "applicableToCart").contains(k)
                            && v.stream().anyMatch(x -> !"true".equals(x) && !"false".equals(x)))
                        fail("Invalid boolean: " + k);
                    if (v.stream().anyMatch(x -> x == null || x.isBlank()))
                        fail("Empty parameter: " + k);
                });
    }

    public static Set<String> allowed(String... filters) {
        var s = new HashSet<>(List.of("page", "size", "sort"));
        s.addAll(List.of(filters));
        return s;
    }

    public static void fail(String message) {
        throw new BusinessValidationException(message);
    }

    public static Instant start(LocalDate date) {
        return date == null ? null : date.atStartOfDay(ZoneId.of("Asia/Ho_Chi_Minh")).toInstant();
    }

    public static Instant end(LocalDate date) {
        try {
            return date == null ? null : start(date.plusDays(1));
        } catch (DateTimeException ex) {
            throw new BusinessValidationException("Date boundary is out of range");
        }
    }

    public static void dates(LocalDate from, LocalDate to) {
        if (from != null && to != null && from.isAfter(to)) fail("Date range is reversed");
        if (to != null) end(to);
    }
}
