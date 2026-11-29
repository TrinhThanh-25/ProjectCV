package com.example.demo.idempotency.persistence;

import com.example.demo.idempotency.response.HttpResponseSnapshot;
import java.util.List;
import java.util.Map;
import java.util.OptionalLong;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Repository;
import org.springframework.transaction.support.TransactionSynchronizationManager;
import tools.jackson.core.type.TypeReference;
import tools.jackson.databind.ObjectMapper;

@Repository
public class IdempotencyRecordRepository {
    private final JdbcTemplate jdbc;
    private final ObjectMapper mapper;

    public IdempotencyRecordRepository(JdbcTemplate jdbc, ObjectMapper mapper) {
        this.jdbc = jdbc;
        this.mapper = mapper;
    }

    public OptionalLong claim(Long principal, String operation, String key, int version,
        String keyId, byte[] fingerprint) {
        requireTransaction();
        List<Long> ids = jdbc.queryForList("""
            INSERT INTO idempotency_records
                (principal_id, operation_id, idempotency_key, fingerprint_version,
                 fingerprint_key_id, request_fingerprint)
            VALUES (?, ?, ?, ?, ?, ?)
            ON CONFLICT (principal_id, operation_id, idempotency_key) DO NOTHING RETURNING id
            """, Long.class, principal, operation, key, version, keyId, fingerprint);
        return ids.isEmpty() ? OptionalLong.empty() : OptionalLong.of(ids.getFirst());
    }

    public StoredRecord find(Long principal, String operation, String key) {
        requireTransaction();
        // A separate statement is essential: the INSERT snapshot can precede the winning commit.
        List<StoredRecord> rows = jdbc.query("""
            SELECT id, fingerprint_version, fingerprint_key_id, request_fingerprint,
                   response_status, response_body, response_headers::text, snapshot_version, completed_at
            FROM idempotency_records WHERE principal_id = ? AND operation_id = ? AND idempotency_key = ?
            """, (result, index) -> {
                if (result.getTimestamp("completed_at") == null || result.getInt("snapshot_version") != 1) {
                    throw new IllegalStateException("Invalid committed idempotency snapshot");
                }
                Map<String, List<String>> headers = mapper.readValue(result.getString(7), new TypeReference<>() {});
                return new StoredRecord(result.getLong(1), result.getInt(2), result.getString(3),
                    result.getBytes(4), new HttpResponseSnapshot(result.getInt(5), result.getBytes(6), headers));
            }, principal, operation, key);
        if (rows.size() != 1) {
            throw new IllegalStateException("Committed idempotency result is unavailable");
        }
        return rows.getFirst();
    }

    public void complete(long id, HttpResponseSnapshot snapshot) {
        requireTransaction();
        int updated = jdbc.update("""
            UPDATE idempotency_records SET response_status = ?, response_body = ?,
                response_headers = CAST(? AS jsonb), snapshot_version = 1, completed_at = clock_timestamp()
            WHERE id = ? AND completed_at IS NULL
            """, snapshot.status(), snapshot.body(), mapper.writeValueAsString(snapshot.headers()), id);
        if (updated != 1) {
            throw new IllegalStateException("Idempotency completion invariant failed");
        }
    }

    private void requireTransaction() {
        if (!TransactionSynchronizationManager.isActualTransactionActive()) {
            throw new IllegalStateException("Idempotency persistence requires the owning transaction");
        }
    }

    public record StoredRecord(long id, int fingerprintVersion, String keyId,
        byte[] fingerprint, HttpResponseSnapshot snapshot) {
        public StoredRecord { fingerprint = fingerprint.clone(); }
        @Override public byte[] fingerprint() { return fingerprint.clone(); }
    }
}
