package com.trinhthanh.marketplace.identity.internal.service.google;

import java.util.Set;

/** The Google client IDs whose ID tokens are accepted. Built from configuration. Empty means every token is refused. */
public record GoogleClientIds(Set<String> allowed) {

    public GoogleClientIds {
        allowed = Set.copyOf(allowed);
    }
}
