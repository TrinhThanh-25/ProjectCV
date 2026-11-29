package com.example.demo.idempotency;

import static org.assertj.core.api.Assertions.*;

import com.example.demo.config.ServiceIntegrationSupport;
import com.example.demo.fixture.user.UserFixtures;
import com.example.demo.idempotency.application.IdempotencyExecutor;
import com.example.demo.idempotency.application.ProtectedOperation;
import com.example.demo.idempotency.fingerprint.FingerprintService;
import com.example.demo.idempotency.persistence.IdempotencyRecordRepository;
import com.example.demo.idempotency.response.*;
import com.example.demo.user.entity.User;
import jakarta.persistence.EntityManager;
import java.io.IOException;
import java.util.*;
import java.util.concurrent.atomic.AtomicInteger;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.transaction.*;

class IdempotencyExecutorServiceIT extends ServiceIntegrationSupport {
    @Autowired IdempotencyExecutor executor;
    @Autowired SnapshotSerializer snapshots;
    @Autowired FingerprintService fingerprints;
    @Autowired IdempotencyRecordRepository records;
    Long user;
    @BeforeEach void createUser(){user=new UserFixtures(entityManager,transactionManager).user();}

    @Test void commitAndExactReplayNeverExecuteBusinessAgain() {
        var executions=new AtomicInteger();
        HttpResponseSnapshot first=run("same",Map.of("field",1L),()->{},()->{
            executions.incrementAndGet();entityManager.find(User.class,user).setDisplayName("original");
            return snapshots.snapshot(201,Map.of("name","original"),Map.of("Location",List.of("/original")));
        });
        inTransaction(()->{entityManager.find(User.class,user).setDisplayName("later");return null;});
        var replay=run("same",Map.of("field",1L),()->{},()->{throw new AssertionError("re-executed");});
        assertThat(replay.body()).isEqualTo(first.body());assertThat(replay.headers()).isEqualTo(first.headers());
        assertThat(executions).hasValue(1);assertThat(name()).isEqualTo("later");
    }

    @Test void callbackAndCheckedSerializationFailureRollBackJpaAndClaim() {
        assertThatThrownBy(()->run("failure",Map.of(),()->{},()->{
            entityManager.find(User.class,user).setDisplayName("must rollback");throw new IOException("failed serialization");
        })).isInstanceOf(RuntimeException.class);
        assertThat(name()).isNull();assertThat(count()).isZero();
        run("failure",Map.of("changedAfterRollback",true),()->{},()->snapshots.snapshot(204,null,Map.of()));
        assertThat(count()).isEqualTo(1);
    }

    @Test void actualSnapshotSerializationFailureRollsBack() {
        assertThatThrownBy(()->run("json-failure",Map.of(),()->{},()->{
            entityManager.find(User.class,user).setDisplayName("must rollback");
            return snapshots.snapshot(200,new BrokenResponse(),Map.of());
        })).isInstanceOf(RuntimeException.class);
        assertThat(name()).isNull();assertThat(count()).isZero();
    }
    public static class BrokenResponse {public String getValue(){throw new IllegalStateException("cannot serialize");}}

    @Test void mismatchRejectsWithoutCallbackOrFailureCache() {
        run("mismatch",Map.of("orderId",1L),()->{},()->snapshots.snapshot(200,null,Map.of()));
        assertThatThrownBy(()->run("mismatch",Map.of("orderId",2L),()->{},()->{throw new AssertionError();}))
            .isInstanceOf(com.example.demo.common.exception.BusinessConflictException.class);
        assertThat(count()).isEqualTo(1);
    }

    @Test void currentAuthorizationIsRequiredForReplay() {
        run("denied",Map.of(),()->{},()->snapshots.snapshot(204,null,Map.of()));
        assertThatThrownBy(()->run("denied",Map.of(),()->{throw new AccessDeniedException("revoked");},()->{throw new AssertionError();}))
            .isInstanceOf(AccessDeniedException.class);
        assertThat(count()).isEqualTo(1);
    }

    @Test void rejectsAmbientTransactionsInsteadOfReturningBeforeOwningCommit() {
        assertThatThrownBy(()->inTransaction(()->run("ambient",Map.of(),()->{},()->snapshots.snapshot(204,null,Map.of()))))
            .isInstanceOf(IllegalStateException.class);
        assertThat(count()).isZero();
    }

    @Test void unknownAcknowledgmentAfterRealCommitDoesNotAutomaticallyExecuteAgain() {
        var ambiguous=new IdempotencyExecutor(new FaultManager(transactionManager,true),records,fingerprints,entityManager);
        assertThatThrownBy(()->ambiguous.execute(user,ProtectedOperation.CHANGE_PASSWORD,List.of("unknown"),Map.of(),()->{},()->{
            entityManager.find(User.class,user).setDisplayName("committed");return snapshots.snapshot(204,null,Map.of());
        })).isInstanceOf(TransactionSystemException.class);
        assertThat(name()).isEqualTo("committed");assertThat(count()).isEqualTo(1);
        assertThat(run("unknown",Map.of(),()->{},()->{throw new AssertionError("automatic re-execution");}).status()).isEqualTo(204);
    }

    @Test void confirmedCommitAbortCannotReturnSuccessOrLeaveClaim() {
        var aborted=new IdempotencyExecutor(new FaultManager(transactionManager,false),records,fingerprints,entityManager);
        assertThatThrownBy(()->aborted.execute(user,ProtectedOperation.CHANGE_PASSWORD,List.of("abort"),Map.of(),()->{},()->{
            entityManager.find(User.class,user).setDisplayName("aborted");return snapshots.snapshot(204,null,Map.of());
        })).isInstanceOf(TransactionSystemException.class);
        assertThat(name()).isNull();assertThat(count()).isZero();
    }

    @Test void historicalCommittedFingerprintRemainsReplayableAfterActiveKeyChanges() {
        run("historical",Map.of("field",1L),()->{},()->snapshots.snapshot(204,null,Map.of()));
        String oldSecret="AAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAA=";
        String newSecret=java.util.Base64.getEncoder().encodeToString("new-verifier-material-32-bytes-xxxxx".getBytes());
        var changed=new FingerprintService(new com.example.demo.idempotency.fingerprint.CanonicalRequestEncoder(
            tools.jackson.databind.json.JsonMapper.builder().build()),
            new com.example.demo.idempotency.config.IdempotencyProperties("next",Map.of("test-v1",oldSecret,"next",newSecret)));
        var updatedInstance=new IdempotencyExecutor(transactionManager,records,changed,entityManager);
        assertThat(updatedInstance.execute(user,ProtectedOperation.CHANGE_PASSWORD,List.of("historical"),Map.of("field",1L),()->{},()->{throw new AssertionError();}).status()).isEqualTo(204);
    }

    private HttpResponseSnapshot run(String key,Map<String,?> inputs,Runnable guard,java.util.concurrent.Callable<HttpResponseSnapshot> action){
        return executor.execute(user,ProtectedOperation.CHANGE_PASSWORD,List.of(key),inputs,guard,action);
    }
    private String name(){return jdbc.queryForObject("select display_name from users where id=?",String.class,user);}
    private long count(){return jdbc.queryForObject("select count(*) from idempotency_records",Long.class);}
    private record FaultManager(PlatformTransactionManager delegate,boolean committed) implements PlatformTransactionManager {
        public TransactionStatus getTransaction(TransactionDefinition definition){return delegate.getTransaction(definition);}
        public void rollback(TransactionStatus status){delegate.rollback(status);}
        public void commit(TransactionStatus status){
            if(committed)delegate.commit(status);else delegate.rollback(status);
            throw new TransactionSystemException(committed?"Commit acknowledgment unavailable":"Confirmed abort");
        }
    }
}
