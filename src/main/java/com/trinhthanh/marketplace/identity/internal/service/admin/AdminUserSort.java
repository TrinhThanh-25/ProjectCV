package com.trinhthanh.marketplace.identity.internal.service.admin;

import java.util.Optional;

/** The orders the Admin list allows. The ID breaks ties, in the same direction. The SQL comes from here, never from input. */
public enum AdminUserSort {
    CREATED_AT_DESC("createdAt,desc", "u.created_at DESC, u.id DESC"),
    CREATED_AT_ASC("createdAt,asc", "u.created_at ASC, u.id ASC"),
    EMAIL_ASC("email,asc", "u.email ASC, u.id ASC"),
    EMAIL_DESC("email,desc", "u.email DESC, u.id DESC");

    private final String parameter;
    private final String orderBy;

    AdminUserSort(String parameter, String orderBy) {
        this.parameter = parameter;
        this.orderBy = orderBy;
    }

    public String parameter() {
        return parameter;
    }

    String orderBy() {
        return orderBy;
    }

    public static Optional<AdminUserSort> parse(String parameter) {
        for (AdminUserSort sort : values()) {
            if (sort.parameter.equals(parameter)) {
                return Optional.of(sort);
            }
        }
        return Optional.empty();
    }
}
