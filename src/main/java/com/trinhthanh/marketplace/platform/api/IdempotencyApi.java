package com.trinhthanh.marketplace.platform.api;

import java.nio.charset.StandardCharsets;
import java.util.UUID;
import java.util.function.Supplier;
import org.jspecify.annotations.Nullable;

/**
 * The idempotency store (concurrency.md#idempotent-requests). It joins the caller's transaction and fails without one,
 * so the key row is committed with the business work or rolled back with it.
 */
public interface IdempotencyApi {

    /**
     * The scope a key is unique in: the User (none for an anonymous endpoint) and the operation, so one key on two
     * operations is two requests. It stands in the store's {@code user_id} column.
     */
    static UUID scope(@Nullable UUID userId, String operation) {
        return UUID.nameUUIDFromBytes((userId + "/" + operation).getBytes(StandardCharsets.UTF_8));
    }

    /**
     * Runs {@code work} once per {@code (userId, key)} for 24 hours and returns its result. A repeat of the same request
     * returns the stored result and does not run the work.
     *
     * @param responseType the type the result is stored as (JSON) and read back as
     * @throws com.trinhthanh.marketplace.shared.error.DomainException {@code IDEMPOTENCY_KEY_PAYLOAD_MISMATCH} (422), when the key
     *     was used with another request
     * @throws org.springframework.transaction.IllegalTransactionStateException when there is no transaction
     */
    <T> T execute(UUID userId, IdempotentRequest request, Class<T> responseType, Supplier<T> work);
}
