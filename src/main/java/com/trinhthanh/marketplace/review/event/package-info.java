/** Named interface {@code review::event}: the rating snapshot {@code review} publishes. Delivery is at least once, so listeners must be idempotent. */
@NullMarked
@NamedInterface("event")
package com.trinhthanh.marketplace.review.event;

import org.jspecify.annotations.NullMarked;
import org.springframework.modulith.NamedInterface;
