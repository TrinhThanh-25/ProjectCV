package com.trinhthanh.marketplace.platform.api;

/**
 * The rate-limiting building block (security.md#abuse-protection). In memory, so it is right for one instance only.
 * A limit is a named entry of {@code marketplace.rate-limit.limits}, with its size and period from configuration.
 */
public interface RateLimitApi {

    /**
     * Takes one token from the bucket of {@code key} under the limit called {@code limit}, for example the client IP
     * or the normalised email.
     *
     * @throws com.trinhthanh.marketplace.shared.error.DomainException {@code RATE_LIMITED} (429) with a
     *     {@code Retry-After} header, when the bucket is empty
     * @throws IllegalArgumentException when no limit has that name, which is a bug in the caller
     */
    void check(String limit, String key);
}
