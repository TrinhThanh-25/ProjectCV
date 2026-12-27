package com.trinhthanh.marketplace.platform.internal.idempotency;

import com.trinhthanh.marketplace.platform.api.IdempotencyApi;
import com.trinhthanh.marketplace.platform.api.IdempotentRequest;
import com.trinhthanh.marketplace.platform.exception.PlatformErrorCode;
import com.trinhthanh.marketplace.platform.internal.repository.IdempotencyKeyRepository;
import com.trinhthanh.marketplace.shared.error.DomainException;
import java.time.Clock;
import java.time.Duration;
import java.time.OffsetDateTime;
import java.util.UUID;
import java.util.function.Supplier;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Propagation;
import org.springframework.transaction.annotation.Transactional;
import tools.jackson.databind.json.JsonMapper;

/** Transactional mode of the store (concurrency.md#idempotent-requests): one insert decides who runs the work. */
@Slf4j
@Service
class IdempotencyStore implements IdempotencyApi {

    private static final Duration TTL = Duration.ofHours(24);

    private final IdempotencyKeyRepository keys;
    private final JsonMapper json;
    private final Clock clock;

    IdempotencyStore(IdempotencyKeyRepository keys, JsonMapper json, Clock clock) {
        this.keys = keys;
        this.json = json;
        this.clock = clock;
    }

    @Override
    @Transactional(propagation = Propagation.MANDATORY)
    public <T> T execute(UUID userId, IdempotentRequest request, Class<T> responseType, Supplier<T> work) {
        OffsetDateTime now = OffsetDateTime.now(clock);
        OffsetDateTime expiresAt = now.plus(TTL);
        UUID key = request.key();
        // A concurrent insert of the same key waits until the first transaction ends, so a double tap never races.
        // An expired row counts as absent: the second statement takes it over in one guarded write.
        boolean claimed = keys.insert(userId, key, request.hash(), expiresAt, now) == 1
                || keys.takeOverExpired(userId, key, request.hash(), expiresAt, now) == 1;
        if (claimed) {
            T result = work.get();
            keys.storeResponse(userId, key, json.writeValueAsString(result));
            return result;
        }
        IdempotencyKeyRepository.Stored stored = keys.find(userId, key);
        if (!stored.requestHash().equals(request.hash())) {
            log.debug("Idempotency key {} of user {} reused with another request", key, userId);
            throw new DomainException(PlatformErrorCode.IDEMPOTENCY_KEY_PAYLOAD_MISMATCH);
        }
        log.debug("Idempotency key {} of user {} replayed", key, userId);
        return json.readValue(stored.response(), responseType);
    }
}
