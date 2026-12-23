/** Named interface {@code catalog::event}: the Product snapshot {@code catalog} publishes. Delivery is at least once, so listeners must be idempotent. */
@NullMarked
@NamedInterface("event")
package com.trinhthanh.marketplace.catalog.event;

import org.jspecify.annotations.NullMarked;
import org.springframework.modulith.NamedInterface;
