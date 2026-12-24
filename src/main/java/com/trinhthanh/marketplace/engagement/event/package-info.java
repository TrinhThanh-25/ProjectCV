/** Named interface {@code engagement::event}: the Follow snapshot {@code engagement} publishes. Delivery is at least once, so listeners must be idempotent. */
@NullMarked
@NamedInterface("event")
package com.trinhthanh.marketplace.engagement.event;

import org.jspecify.annotations.NullMarked;
import org.springframework.modulith.NamedInterface;
