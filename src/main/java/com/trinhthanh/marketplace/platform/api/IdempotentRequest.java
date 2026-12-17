package com.trinhthanh.marketplace.platform.api;

import java.util.UUID;

/**
 * The {@code Idempotency-Key} of a request and the hash of the request it came with. A controller declares it as a
 * parameter and passes it to {@link IdempotencyApi}; {@code platform} resolves it, so a missing or malformed header is
 * a 400 {@code VALIDATION_FAILED} before the controller runs.
 */
public record IdempotentRequest(UUID key, String hash) {}
