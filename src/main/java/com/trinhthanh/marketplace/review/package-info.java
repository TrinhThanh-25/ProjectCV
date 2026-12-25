/**
 * What Buyers say about what they bought. It records each Order item of a completed Order as a reviewable Order
 * item, lists a Buyer's Pending reviews, and takes their Reviews with the Product's rating totals. Owns the tables
 * {@code reviewable_items}, {@code reviews}, {@code review_images} and {@code product_rating_stats}. Depends on {@code shared}, on
 * {@code order::event} (the {@code OrderCompletedEvent} that makes an Order item reviewable) and on
 * {@code identity::api}, {@code identity::id} (the caller) and {@code identity::profile-read} (the reviewer snapshot), and on
 * {@code media::api} and {@code media::exception} (the photos). {@code platform::api} (idempotency, rate limit) arrives with the tickets that use it. It never reads {@code order} or {@code catalog}: the event carries what it shows.
 */
@NullMarked
@ApplicationModule(
        id = "review",
        displayName = "Review",
        allowedDependencies = {
            "shared",
            "order::event",
            "identity::api",
            "identity::id",
            "identity::profile-read",
            "media::api",
            "media::exception",
            "platform::api"
        })
package com.trinhthanh.marketplace.review;

import org.jspecify.annotations.NullMarked;
import org.springframework.modulith.ApplicationModule;
