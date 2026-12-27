package com.trinhthanh.marketplace.shop.id;

import com.trinhthanh.marketplace.shared.id.TypedId;
import java.util.Objects;
import java.util.UUID;

/** The ID of a Shop. */
public record ShopId(UUID value) implements TypedId {

    public ShopId {
        Objects.requireNonNull(value, "value");
    }
}
