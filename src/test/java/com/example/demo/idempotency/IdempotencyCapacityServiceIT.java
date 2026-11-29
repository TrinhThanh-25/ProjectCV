package com.example.demo.idempotency;

import static org.assertj.core.api.Assertions.*;
import static org.mockito.Mockito.mock;
import com.example.demo.config.ServiceIntegrationSupport;
import com.example.demo.idempotency.application.*;
import com.example.demo.idempotency.fingerprint.FingerprintService;
import com.example.demo.idempotency.persistence.IdempotencyRecordRepository;
import com.example.demo.idempotency.response.*;
import com.zaxxer.hikari.HikariConfig;
import com.zaxxer.hikari.HikariDataSource;
import jakarta.persistence.EntityManager;
import java.util.*;
import java.util.concurrent.*;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.jdbc.datasource.DataSourceTransactionManager;
import tools.jackson.databind.ObjectMapper;

class IdempotencyCapacityServiceIT extends ServiceIntegrationSupport {
    @Autowired org.testcontainers.postgresql.PostgreSQLContainer postgres;
    @Autowired IdempotencyExecutor engine;
    @Autowired FingerprintService fingerprints;
    @Autowired SnapshotSerializer snapshots;
    @Autowired ObjectMapper mapper;

    @Test void separateInstancePoolCoordinatesAgainstTheSameDatabase() throws Exception {
        try(var dataSource=pool(2);var threads=Executors.newFixedThreadPool(2)) {
            var otherJdbc=new JdbcTemplate(dataSource);
            var other=new IdempotencyExecutor(new DataSourceTransactionManager(dataSource),
                new IdempotencyRecordRepository(otherJdbc,mapper),fingerprints,mock(EntityManager.class));
            var release=new CountDownLatch(1);var claimed=new CountDownLatch(1);
            Future<HttpResponseSnapshot> owner=threads.submit(()->engine.execute(1L,ProtectedOperation.CHANGE_PASSWORD,List.of("instance"),Map.of(),()->{},()->{
                claimed.countDown();await(release);return snapshots.snapshot(200,Map.of("original",true),Map.of());
            }));
            assertThat(claimed.await(15,TimeUnit.SECONDS)).isTrue();
            Future<HttpResponseSnapshot> remote=threads.submit(()->other.execute(1L,ProtectedOperation.CHANGE_PASSWORD,List.of("instance"),Map.of(),()->{},()->{throw new AssertionError("duplicate remote execution");}));
            try {awaitWait();assertThat(remote.isDone()).isFalse();}finally{release.countDown();}
            assertThat(remote.get(15,TimeUnit.SECONDS).body()).isEqualTo(owner.get(15,TimeUnit.SECONDS).body());
        }
    }

    @Test void ownerAndWaiterConsumePoolConnectionsAndUnrelatedAcquisitionCanFail() throws Exception {
        // This bounded pool acquisition timeout exists only in the disposable test pool.
        try(var dataSource=pool(2);var threads=Executors.newFixedThreadPool(2)) {
            var isolatedJdbc=new JdbcTemplate(dataSource);
            var isolated=new IdempotencyExecutor(new DataSourceTransactionManager(dataSource),
                new IdempotencyRecordRepository(isolatedJdbc,mapper),fingerprints,mock(EntityManager.class));
            var release=new CountDownLatch(1);var claimed=new CountDownLatch(1);
            Future<?> owner=threads.submit(()->isolated.execute(1L,ProtectedOperation.CHANGE_PASSWORD,List.of("capacity"),Map.of(),()->{},()->{
                claimed.countDown();await(release);return snapshots.snapshot(204,null,Map.of());
            }));
            assertThat(claimed.await(15,TimeUnit.SECONDS)).isTrue();
            Future<?> waiter=threads.submit(()->isolated.execute(1L,ProtectedOperation.CHANGE_PASSWORD,List.of("capacity"),Map.of(),()->{},()->{throw new AssertionError();}));
            try {
                awaitWait();assertThat(dataSource.getHikariPoolMXBean().getActiveConnections()).isEqualTo(2);
                assertThatThrownBy(()->{try(var ignored=dataSource.getConnection()) {}})
                    .isInstanceOf(java.sql.SQLTransientConnectionException.class);
            }finally{release.countDown();}
            owner.get(15,TimeUnit.SECONDS);waiter.get(15,TimeUnit.SECONDS);
        }
    }
    private HikariDataSource pool(int size){
        var config=new HikariConfig();config.setJdbcUrl(postgres.getJdbcUrl());config.setUsername(postgres.getUsername());
        config.setPassword(postgres.getPassword());config.setMaximumPoolSize(size);config.setMinimumIdle(0);
        config.setConnectionTimeout(1000);return new HikariDataSource(config);
    }
    private void awaitWait(){
        long end=System.nanoTime()+TimeUnit.SECONDS.toNanos(15);
        while(System.nanoTime()<end){if(jdbc.queryForObject("select count(*) from pg_stat_activity where datname=current_database() and wait_event_type='Lock' and query like '%idempotency_records%'",Long.class)>0)return;Thread.onSpinWait();}
        fail("Expected unique-index wait");
    }
    private static void await(CountDownLatch latch){try{if(!latch.await(20,TimeUnit.SECONDS))throw new AssertionError("gate");}catch(InterruptedException e){Thread.currentThread().interrupt();throw new AssertionError(e);}}
}
