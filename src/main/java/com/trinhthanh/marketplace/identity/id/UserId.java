package com.trinhthanh.marketplace.identity.id;

import com.trinhthanh.marketplace.shared.id.TypedId;
import java.util.Objects;
import java.util.UUID;

/**
 * The ID of a user account. The account events carry it, so a module that reads an event also depends on {@code
 * identity::id}.
 */
public record UserId(UUID value) implements TypedId {

    public UserId {
        Objects.requireNonNull(value, "value");
    }
}
