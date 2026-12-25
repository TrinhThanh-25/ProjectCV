/**
 * What Buyers say about what they bought. So far it records each Order item of a completed Order as a reviewable Order
 * item and lists a Buyer's Pending reviews. Owns the table {@code reviewable_items}. Depends on {@code shared}, on
 * {@code order::event} (the {@code OrderCompletedEvent} that makes an Order item reviewable) and on
 * {@code identity::api} and {@code identity::id} (the caller). {@code platform::api} (idempotency, rate limit) arrives
 * with the tickets that use it. It never reads {@code order} or {@code catalog}: the event carries what it shows.
 */
@NullMarked
@ApplicationModule(
        id = "review",
        displayName = "Review",
        allowedDependencies = {"shared", "order::event", "identity::api", "identity::id", "platform::api"})
package com.trinhthanh.marketplace.review;

import org.jspecify.annotations.NullMarked;
import org.springframework.modulith.ApplicationModule;
