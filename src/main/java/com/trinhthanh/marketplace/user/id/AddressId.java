package com.trinhthanh.marketplace.user.id;

import com.trinhthanh.marketplace.shared.id.TypedId;
import java.util.Objects;
import java.util.UUID;

/** The ID of an Address: a place a User wants purchases sent. Checkout holds it to copy the Address onto Orders. */
public record AddressId(UUID value) implements TypedId {

    public AddressId {
        Objects.requireNonNull(value, "value");
    }
}
