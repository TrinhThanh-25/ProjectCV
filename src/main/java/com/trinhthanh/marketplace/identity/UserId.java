package com.trinhthanh.marketplace.identity;

import com.trinhthanh.marketplace.shared.id.TypedId;
import java.util.Objects;
import java.util.UUID;
import org.springframework.modulith.NamedInterface;

/**
 * The ID of a user account. It is part of the {@code events} named interface because the account events carry it, so a
 * module that reads an event can read the ID.
 */
@NamedInterface("events")
public record UserId(UUID value) implements TypedId {

    public UserId {
        Objects.requireNonNull(value, "value");
    }
}
