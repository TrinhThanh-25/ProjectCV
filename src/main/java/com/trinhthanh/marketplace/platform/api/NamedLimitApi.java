package com.trinhthanh.marketplace.platform.api;

/** One named limit, taken from {@link RateLimitApi#limit}. */
@FunctionalInterface
public interface NamedLimitApi {

    /**
     * Takes one token from the bucket of {@code key}, for example the client IP or the normalised email.
     *
     * @throws com.trinhthanh.marketplace.shared.error.DomainException {@code RATE_LIMITED} (429) with a
     *     {@code Retry-After} header, when the bucket is empty
     */
    void take(String key);
}
