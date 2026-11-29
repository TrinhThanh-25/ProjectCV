package com.trinhthanh.marketplace.shared.id;

import java.util.Objects;
import java.util.UUID;

/** The ID of a user account. */
public record UserId(UUID value) implements TypedId {

    public UserId {
        Objects.requireNonNull(value, "value");
    }
}
