package com.trinhthanh.marketplace.identity.id;

import com.trinhthanh.marketplace.shared.id.TypedId;
import java.util.Objects;
import java.util.UUID;

/** The ID of a Session: one sign-in by a user on one device. It is the {@code sid} claim of an access token. */
public record SessionId(UUID value) implements TypedId {

    public SessionId {
        Objects.requireNonNull(value, "value");
    }
}
