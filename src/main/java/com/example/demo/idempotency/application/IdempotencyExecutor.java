package com.example.demo.idempotency.application;

import com.example.demo.common.exception.BusinessConflictException;
import com.example.demo.common.exception.DataConsistencyException;
import com.example.demo.idempotency.fingerprint.FingerprintService;
import com.example.demo.idempotency.persistence.IdempotencyRecordRepository;
import com.example.demo.idempotency.response.HttpResponseSnapshot;
import jakarta.persistence.EntityManager;
import java.security.MessageDigest;
import java.util.List;
import java.util.Map;
import java.util.OptionalLong;
import java.util.concurrent.Callable;
import org.springframework.stereotype.Service;
import org.springframework.transaction.PlatformTransactionManager;
import org.springframework.transaction.TransactionDefinition;
import org.springframework.transaction.support.TransactionSynchronizationManager;
import org.springframework.transaction.support.TransactionTemplate;

@Service
public class IdempotencyExecutor {
    private final TransactionTemplate transaction;
    private final IdempotencyRecordRepository records;
    private final FingerprintService fingerprints;
    private final EntityManager entityManager;

    public IdempotencyExecutor(PlatformTransactionManager manager, IdempotencyRecordRepository records,
        FingerprintService fingerprints, EntityManager entityManager) {
        this.transaction = new TransactionTemplate(manager);
        this.transaction.setIsolationLevel(TransactionDefinition.ISOLATION_READ_COMMITTED);
        this.records = records;
        this.fingerprints = fingerprints;
        this.entityManager = entityManager;
    }

    public HttpResponseSnapshot execute(Long principal, ProtectedOperation operation, List<String> keys,
        Map<String, ?> inputs, Runnable authorize, Callable<HttpResponseSnapshot> callback) {
        String key = IdempotencyKeyValidator.validate(keys);
        if (TransactionSynchronizationManager.isActualTransactionActive()) {
            throw new IllegalStateException("Idempotency executor must own the outer transaction");
        }
        String keyId = fingerprints.activeKeyId();
        byte[] fingerprint = fingerprints.fingerprint(principal, operation.id(), inputs, 1, keyId);
        // No retry, timeout, lease or independently committed reservation. execute returns after COMMIT.
        return transaction.execute(status -> {
            OptionalLong claim = records.claim(principal, operation.id(), key, 1, keyId, fingerprint);
            authorize.run(); // Fresh account/permission/ownership check after any unique-index wait.
            if (claim.isEmpty()) {
                IdempotencyRecordRepository.StoredRecord winner = records.find(principal, operation.id(), key);
                byte[] incoming = fingerprints.fingerprint(principal, operation.id(), inputs,
                    winner.fingerprintVersion(), winner.keyId());
                if (!MessageDigest.isEqual(winner.fingerprint(), incoming)) {
                    throw new BusinessConflictException("Idempotency-Key request fingerprint mismatch");
                }
                return winner.snapshot();
            }
            HttpResponseSnapshot snapshot;
            try {
                snapshot = callback.call(); // Includes complete response serialization before commit.
            } catch (RuntimeException exception) {
                throw exception;
            } catch (Exception exception) {
                throw new DataConsistencyException("Protected operation failed before commit");
            }
            if (snapshot == null) {
                throw new IllegalStateException("Protected operation did not finalize its response");
            }
            records.complete(claim.getAsLong(), snapshot);
            entityManager.flush();
            return snapshot;
        });
    }
}
