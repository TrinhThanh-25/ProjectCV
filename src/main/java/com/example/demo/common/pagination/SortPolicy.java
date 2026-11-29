package com.example.demo.common.pagination;

import com.example.demo.common.validation.FilterParameters;

import org.springframework.data.domain.*;
import org.springframework.util.MultiValueMap;

import java.util.*;

public final class SortPolicy {
    private SortPolicy() {}

    public static Pageable review(Pageable p, MultiValueMap<String, String> raw) {
        if (p.getSort().getOrderFor("rating") == null) return p;
        for (String expression : raw.getOrDefault("sort", List.of()))
            if (expression.equalsIgnoreCase("createdAt,asc") || expression.equals("createdAt"))
                FilterParameters.fail("Rating requires createdAt DESC");
        var result = new ArrayList<Sort.Order>();
        for (var o : p.getSort()) {
            if (!o.getProperty().equals("createdAt")) {
                result.add(o);
                if (o.getProperty().equals("rating")) result.add(Sort.Order.desc("createdAt"));
            }
        }
        return PageRequest.of(p.getPageNumber(), p.getPageSize(), Sort.by(result));
    }
}
