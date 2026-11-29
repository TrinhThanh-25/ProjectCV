package com.example.demo.common.validation;

import static org.assertj.core.api.Assertions.*;

import com.example.demo.catalog.dto.request.ProductFilter;
import com.example.demo.common.pagination.SortPolicy;
import com.example.demo.order.dto.request.OrderFilter;
import com.example.demo.order.enums.*;

import org.junit.jupiter.api.Test;
import org.springframework.data.domain.*;
import org.springframework.util.LinkedMultiValueMap;

import java.math.BigDecimal;
import java.time.*;
import java.util.*;

class FilterContractTest {
    @Test
    void rejectsDeferredSearchAndCategory() {
        for (String key : List.of("keyword", "categoryId", "orderNumber", "productName")) {
            var p = new LinkedMultiValueMap<String, String>();
            p.add(key, "x");
            assertThatThrownBy(
                            () ->
                                    FilterParameters.validate(
                                            p,
                                            FilterParameters.allowed("minPrice"),
                                            Set.of("sort")))
                    .isInstanceOf(
                            com.example.demo.common.exception.BusinessValidationException.class);
        }
    }

    @Test
    void rejectsRepeatedScalarButAllowsRepeatedSort() {
        var p = new LinkedMultiValueMap<String, String>();
        p.add("minPrice", "1");
        p.add("minPrice", "2");
        assertThatThrownBy(
                        () ->
                                FilterParameters.validate(
                                        p, FilterParameters.allowed("minPrice"), Set.of("sort")))
                .isInstanceOf(RuntimeException.class);
    }

    @Test
    void rejectsReversedRangesAndStatusTabCombination() {
        var f = new ProductFilter();
        f.setMinPrice(BigDecimal.TEN);
        f.setMaxPrice(BigDecimal.ONE);
        assertThatThrownBy(f::validate).isInstanceOf(RuntimeException.class);
        var o = new OrderFilter();
        o.setTab(OrderTab.ALL);
        o.getStatus().add(OrderStatus.PENDING);
        assertThatThrownBy(o::validate).isInstanceOf(RuntimeException.class);
    }

    @Test
    void dateWindowIsVietnamCalendarDay() {
        var day = LocalDate.of(2026, 11, 24);
        assertThat(FilterParameters.start(day)).isEqualTo(Instant.parse("2026-11-23T17:00:00Z"));
        assertThat(FilterParameters.end(day)).isEqualTo(Instant.parse("2026-11-24T17:00:00Z"));
    }

    @Test
    void ratingTimeSortIsMandatory() {
        var p = PageRequest.of(0, 20, Sort.by(Sort.Order.desc("rating"), Sort.Order.asc("id")));
        var raw = new LinkedMultiValueMap<String, String>();
        raw.add("sort", "rating,desc");
        assertThat(
                        SortPolicy.review(p, raw).getSort().stream()
                                .map(Sort.Order::getProperty)
                                .toList())
                .containsExactly("rating", "createdAt", "id");
        raw.add("sort", "createdAt,asc");
        assertThatThrownBy(() -> SortPolicy.review(p, raw)).isInstanceOf(RuntimeException.class);
    }
}
