/** Named interface {@code inventory::event}: the Stock snapshot {@code inventory} publishes. Delivery is at least once, so listeners must be idempotent. */
@NullMarked
@NamedInterface("event")
package com.trinhthanh.marketplace.inventory.event;

import org.jspecify.annotations.NullMarked;
import org.springframework.modulith.NamedInterface;
