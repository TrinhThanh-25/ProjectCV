/** Named interface {@code shop::event}: the Shop snapshot {@code shop} publishes. Delivery is at least once, so listeners must be idempotent. */
@NullMarked
@NamedInterface("event")
package com.trinhthanh.marketplace.shop.event;

import org.jspecify.annotations.NullMarked;
import org.springframework.modulith.NamedInterface;
