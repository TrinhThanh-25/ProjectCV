/** Named interface {@code identity::event}: The account events {@code identity} publishes. Delivery is at least once, so listeners must be idempotent. */
@NullMarked
@NamedInterface("event")
package com.trinhthanh.marketplace.identity.event;

import org.jspecify.annotations.NullMarked;
import org.springframework.modulith.NamedInterface;
