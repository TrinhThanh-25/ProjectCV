/** Named interface {@code order::event}: the events {@code order} publishes. Delivery is at least once, so listeners must be idempotent. */
@NullMarked
@NamedInterface("event")
package com.trinhthanh.marketplace.order.event;

import org.jspecify.annotations.NullMarked;
import org.springframework.modulith.NamedInterface;
