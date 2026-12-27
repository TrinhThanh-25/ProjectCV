package com.trinhthanh.marketplace.identity.internal.service.admin;

import java.util.List;
import java.util.Locale;
import java.util.Set;
import java.util.stream.Collectors;

/**
 * The emails the operator lists as Admins, each trimmed and in lower case like a login email. Empty by default. Built
 * from configuration in the {@code config} package.
 */
public record AdminEmails(Set<String> values) {

    public AdminEmails {
        values = Set.copyOf(values);
    }

    public static AdminEmails of(List<String> raw) {
        return new AdminEmails(raw.stream()
                .map(e -> e.strip().toLowerCase(Locale.ROOT))
                .filter(e -> !e.isEmpty())
                .collect(Collectors.toSet()));
    }
}
