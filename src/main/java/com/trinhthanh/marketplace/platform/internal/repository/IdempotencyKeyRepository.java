package com.trinhthanh.marketplace.platform.internal.repository;

import java.time.OffsetDateTime;
import java.util.UUID;
import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.stereotype.Repository;

/** The SQL of the idempotency store (concurrency.md#idempotent-requests). */
@Repository
public class IdempotencyKeyRepository {

    /** A stored key: the hash of the request that claimed it and the JSON of its result. */
    public record Stored(String requestHash, String response) {}

    private final JdbcClient jdbc;

    IdempotencyKeyRepository(JdbcClient jdbc) {
        this.jdbc = jdbc;
    }

    /** Claims the key. Returns 0 when the row exists; a concurrent claim of the same key waits for the first. */
    public int insert(UUID userId, UUID key, String hash, OffsetDateTime expiresAt, OffsetDateTime now) {
        return jdbc.sql("""
                insert into idempotency_keys (user_id, key, request_hash, expires_at, created_at)
                values (:user, :key, :hash, :expires, :now)
                on conflict (user_id, key) do nothing
                """)
                .param("user", userId)
                .param("key", key)
                .param("hash", hash)
                .param("expires", expiresAt)
                .param("now", now)
                .update();
    }

    /** Takes over a row past its expiry as if it were absent. Returns 0 when the row is live. */
    public int takeOverExpired(UUID userId, UUID key, String hash, OffsetDateTime expiresAt, OffsetDateTime now) {
        return jdbc.sql("""
                update idempotency_keys
                set request_hash = :hash, response = null, expires_at = :expires, created_at = :now
                where user_id = :user and key = :key and expires_at <= :now
                """)
                .param("user", userId)
                .param("key", key)
                .param("hash", hash)
                .param("expires", expiresAt)
                .param("now", now)
                .update();
    }

    /** Deletes every row past its expiry in one statement. Returns how many went. */
    public int deleteExpired(OffsetDateTime now) {
        return jdbc.sql("delete from idempotency_keys where expires_at <= :now")
                .param("now", now)
                .update();
    }

    public void storeResponse(UUID userId, UUID key, String responseJson) {
        jdbc.sql("update idempotency_keys set response = cast(:response as jsonb) where user_id = :user and key = :key")
                .param("response", responseJson)
                .param("user", userId)
                .param("key", key)
                .update();
    }

    public Stored find(UUID userId, UUID key) {
        return jdbc.sql(
                        "select request_hash, response::text from idempotency_keys where user_id = :user and key = :key")
                .param("user", userId)
                .param("key", key)
                .query((rs, n) -> new Stored(rs.getString(1), rs.getString(2)))
                .single();
    }
}
