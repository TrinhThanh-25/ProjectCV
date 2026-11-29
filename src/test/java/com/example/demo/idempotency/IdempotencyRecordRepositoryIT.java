package com.example.demo.idempotency;

import static org.assertj.core.api.Assertions.*;

import com.example.demo.config.ServiceIntegrationSupport;
import com.example.demo.idempotency.persistence.IdempotencyRecordRepository;
import com.example.demo.idempotency.response.HttpResponseSnapshot;
import java.util.*;
import java.util.concurrent.*;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.transaction.support.TransactionTemplate;

class IdempotencyRecordRepositoryIT extends ServiceIntegrationSupport {
    @Autowired org.testcontainers.postgresql.PostgreSQLContainer postgres;
    @Autowired IdempotencyRecordRepository repository;
    private final byte[] digest = new byte[32];

    @Test
    void commitsOnlyCompleteSnapshotsAndPreservesOriginalBytes() {
        long id=inTransaction(() -> {
            long claimed=repository.claim(1L,"op","Key",1,"test-v1",digest).orElseThrow();
            repository.complete(claimed,new HttpResponseSnapshot(201,new byte[]{1,2,3},Map.of("Location",List.of("/original/9"))));
            return claimed;
        });
        inTransaction(() -> {
            assertThat(repository.claim(1L,"op","Key",1,"test-v1",digest)).isEmpty();
            var saved=repository.find(1L,"op","Key");
            assertThat(saved.id()).isEqualTo(id);
            assertThat(saved.snapshot().body()).containsExactly(1,2,3);
            assertThat(saved.snapshot().headers()).containsEntry("Location",List.of("/original/9"));
            return null;
        });
    }

    @Test
    void incompleteClaimsCannotCommitEvenIfCallerForgetsFinalization() {
        assertThatThrownBy(() -> inTransaction(() -> repository.claim(1L,"op","incomplete",1,"test-v1",digest)))
            .isInstanceOf(RuntimeException.class);
        assertThat(jdbc.queryForObject("select count(*) from idempotency_records where idempotency_key='incomplete'",Long.class)).isZero();
    }

    @Test
    void partiallyFinalizedRowCannotExploitSqlNullCheckSemantics() {
        assertThatThrownBy(() -> inTransaction(() -> {
            jdbc.update("""
                INSERT INTO idempotency_records (principal_id,operation_id,idempotency_key,
                    fingerprint_version,fingerprint_key_id,request_fingerprint,response_status,
                    response_body,response_headers,snapshot_version,completed_at)
                VALUES (1,'op','partial',1,'test-v1',?,NULL,?,CAST('{}' AS jsonb),1,now())
                """, digest, new byte[0]);
            return null;
        })).isInstanceOf(RuntimeException.class);
        assertThat(jdbc.queryForObject("select count(*) from idempotency_records",Long.class)).isZero();
    }

    @Test
    void rollbackRemovesClaimAndAllowsDifferentFingerprint() {
        assertThatThrownBy(() -> inTransaction(() -> {
            repository.claim(1L,"op","rollback",1,"test-v1",digest);
            throw new IllegalStateException("business failure");
        })).isInstanceOf(IllegalStateException.class);
        inTransaction(() -> {
            byte[] changed=new byte[32];changed[0]=1;
            long id=repository.claim(1L,"op","rollback",1,"test-v1",changed).orElseThrow();
            repository.complete(id,new HttpResponseSnapshot(204,new byte[0],Map.of()));
            return null;
        });
    }

    @Test
    void uniqueInsertWaitsThenSeparateSelectSeesCommittedWinner() throws Exception {
        try (var pool=Executors.newFixedThreadPool(2)) {
            var claimed=new CountDownLatch(1);var release=new CountDownLatch(1);var secondStarted=new CountDownLatch(1);
            Future<?> owner=pool.submit(() -> inTransaction(() -> {
                long id=repository.claim(1L,"op","wait",1,"test-v1",digest).orElseThrow();
                claimed.countDown();await(release);
                repository.complete(id,new HttpResponseSnapshot(200,new byte[]{9},Map.of()));return null;
            }));
            assertThat(claimed.await(15,TimeUnit.SECONDS)).isTrue();
            Future<?> waiter=pool.submit(() -> inTransaction(() -> {
                secondStarted.countDown();
                assertThat(repository.claim(1L,"op","wait",1,"test-v1",digest)).isEmpty();
                assertThat(repository.find(1L,"op","wait").snapshot().body()).containsExactly(9);return null;
            }));
            assertThat(secondStarted.await(15,TimeUnit.SECONDS)).isTrue();
            try {
                awaitDatabaseWait();
                assertThat(waiter.isDone()).isFalse();
            } finally {release.countDown();}
            owner.get(15,TimeUnit.SECONDS);waiter.get(15,TimeUnit.SECONDS);
        }
    }

    @Test
    void additiveMigrationUpgradesAnExistingV9SchemaWithoutRewritingHistory() {
        String schema="idem_upgrade_"+java.util.UUID.randomUUID().toString().replace("-","");
        var before=org.flywaydb.core.Flyway.configure().dataSource(postgres.getJdbcUrl(),postgres.getUsername(),postgres.getPassword())
            .schemas(schema).defaultSchema(schema).locations("classpath:db/migration").target("9").load();
        before.migrate();
        assertThat(before.info().current().getVersion().getVersion()).isEqualTo("9");
        var upgrade=org.flywaydb.core.Flyway.configure().dataSource(postgres.getJdbcUrl(),postgres.getUsername(),postgres.getPassword())
            .schemas(schema).defaultSchema(schema).locations("classpath:db/migration").load();
        assertThat(upgrade.migrate().migrationsExecuted).isEqualTo(1);
        assertThat(upgrade.info().current().getVersion().getVersion()).isEqualTo("10");
        assertThat(jdbc.queryForObject("select count(*) from "+schema+".idempotency_records",Long.class)).isZero();
    }

    private void awaitDatabaseWait() {
        long deadline=System.nanoTime()+TimeUnit.SECONDS.toNanos(15);
        while(System.nanoTime()<deadline) {
            Long count=jdbc.queryForObject("select count(*) from pg_stat_activity where datname=current_database() and wait_event_type='Lock' and query like '%idempotency_records%'",Long.class);
            if(count!=null && count>0)return;
            Thread.onSpinWait();
        }
        fail("Contender never entered PostgreSQL unique-constraint wait");
    }
    private static void await(CountDownLatch latch) {
        try {if(!latch.await(20,TimeUnit.SECONDS))throw new AssertionError("Test gate expired");}
        catch(InterruptedException exception){Thread.currentThread().interrupt();throw new AssertionError(exception);}
    }
}
