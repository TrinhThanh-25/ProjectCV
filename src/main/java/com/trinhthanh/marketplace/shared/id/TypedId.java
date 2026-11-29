package com.trinhthanh.marketplace.shared.id;

import java.util.UUID;

/**
 * Contract for a typed entity ID: a record wrapping a UUIDv7. Each module adds its own ID record here when the module
 * is born, so IDs of different entities can't be mixed up.
 */
public interface TypedId {

    UUID value();
}
