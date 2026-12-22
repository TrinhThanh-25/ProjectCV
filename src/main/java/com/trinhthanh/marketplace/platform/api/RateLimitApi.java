package com.trinhthanh.marketplace.platform.api;

/**
 * The rate-limiting building block (security.md#abuse-protection). In memory, so it is right for one instance only.
 * A limit is a named entry of {@code marketplace.rate-limit.limits}, with its size and period from configuration.
 */
public interface RateLimitApi {

    /**
     * Takes the limit called {@code name}. A caller does this in its constructor, so a name missing from configuration
     * stops the application instead of failing on the first request.
     *
     * @throws IllegalStateException naming the limit, when none has that name
     */
    NamedLimitApi limit(String name);
}
