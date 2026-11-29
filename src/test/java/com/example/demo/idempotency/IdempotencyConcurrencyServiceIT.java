package com.example.demo.idempotency;

import static org.assertj.core.api.Assertions.*;
import com.example.demo.config.ServiceIntegrationSupport;
import com.example.demo.idempotency.application.*;
import com.example.demo.idempotency.response.*;
import java.util.*;
import java.util.concurrent.*;
import java.util.concurrent.atomic.*;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.security.access.AccessDeniedException;

class IdempotencyConcurrencyServiceIT extends ServiceIntegrationSupport {
    @Autowired IdempotencyExecutor engine;
    @Autowired SnapshotSerializer snapshots;

    @ParameterizedTest
    @CsvSource({"false,false","false,true","true,false","true,true"})
    void waitersFollowCommittedFingerprintOrClaimAfterRollback(boolean rollback,boolean mismatch) throws Exception {
        var release=new CountDownLatch(1);var claimed=new CountDownLatch(1);var calls=new AtomicInteger();
        try(var pool=Executors.newFixedThreadPool(2)) {
            Future<HttpResponseSnapshot> owner=pool.submit(()->run("timeline",1L,()->{},()->{
                calls.incrementAndGet();claimed.countDown();await(release);
                if(rollback)throw new IllegalStateException("rollback owner");
                return snapshots.snapshot(200,Map.of("winner",1),Map.of());
            }));
            assertThat(claimed.await(15,TimeUnit.SECONDS)).isTrue();
            Future<HttpResponseSnapshot> contender=pool.submit(()->run("timeline",mismatch?2L:1L,()->{},()->{
                calls.incrementAndGet();return snapshots.snapshot(200,Map.of("winner",2),Map.of());
            }));
            try {awaitWaiters(1);assertThat(contender.isDone()).isFalse();}finally{release.countDown();}
            if(rollback)assertThatThrownBy(()->owner.get(15,TimeUnit.SECONDS)).hasCauseInstanceOf(IllegalStateException.class);
            else owner.get(15,TimeUnit.SECONDS);
            if(!rollback && mismatch)assertThatThrownBy(()->contender.get(15,TimeUnit.SECONDS))
                .hasCauseInstanceOf(com.example.demo.common.exception.BusinessConflictException.class);
            else assertThat(contender.get(15,TimeUnit.SECONDS).status()).isEqualTo(200);
            assertThat(calls).hasValue(rollback?2:1);
            assertThat(jdbc.queryForObject("select count(*) from idempotency_records",Long.class)).isEqualTo(1);
        }
    }

    @Test void severalWaitersReplayOneExecutionWithoutFifoAssumption() throws Exception {
        var release=new CountDownLatch(1);var claimed=new CountDownLatch(1);var calls=new AtomicInteger();
        try(var pool=Executors.newFixedThreadPool(4)) {
            Future<?> owner=pool.submit(()->run("many",1L,()->{},()->{calls.incrementAndGet();claimed.countDown();await(release);return snapshots.snapshot(204,null,Map.of());}));
            assertThat(claimed.await(15,TimeUnit.SECONDS)).isTrue();
            List<Future<HttpResponseSnapshot>> waiters=new ArrayList<>();
            for(int i=0;i<3;i++)waiters.add(pool.submit(()->run("many",1L,()->{},()->{throw new AssertionError("duplicate business execution");})));
            try {awaitWaiters(3);}finally{release.countDown();}
            owner.get(15,TimeUnit.SECONDS);
            for(var waiter:waiters)assertThat(waiter.get(15,TimeUnit.SECONDS).status()).isEqualTo(204);
            assertThat(calls).hasValue(1);
        }
    }

    @Test void authorizationIsReevaluatedAfterTheDatabaseWait() throws Exception {
        var release=new CountDownLatch(1);var claimed=new CountDownLatch(1);var allowed=new AtomicBoolean(true);
        try(var pool=Executors.newFixedThreadPool(2)) {
            Future<?> owner=pool.submit(()->run("authwait",1L,()->{},()->{claimed.countDown();await(release);return snapshots.snapshot(204,null,Map.of());}));
            assertThat(claimed.await(15,TimeUnit.SECONDS)).isTrue();
            Future<?> waiter=pool.submit(()->run("authwait",1L,()->{if(!allowed.get())throw new AccessDeniedException("revoked while waiting");},()->{throw new AssertionError();}));
            try {awaitWaiters(1);allowed.set(false);}finally{release.countDown();}
            owner.get(15,TimeUnit.SECONDS);
            assertThatThrownBy(()->waiter.get(15,TimeUnit.SECONDS)).hasCauseInstanceOf(AccessDeniedException.class);
        }
    }

    @Test void cancellingWaitingStatementDoesNotCancelOwnerOrCreateFailureRecord() throws Exception {
        var release=new CountDownLatch(1);var claimed=new CountDownLatch(1);
        try(var pool=Executors.newFixedThreadPool(2)) {
            Future<?> owner=pool.submit(()->run("cancel",1L,()->{},()->{claimed.countDown();await(release);return snapshots.snapshot(204,null,Map.of());}));
            assertThat(claimed.await(15,TimeUnit.SECONDS)).isTrue();
            Future<?> waiter=pool.submit(()->run("cancel",1L,()->{},()->{throw new AssertionError();}));
            try {
                awaitWaiters(1);
                Integer pid=jdbc.queryForObject("select pid from pg_stat_activity where datname=current_database() and wait_event_type='Lock' and query like '%idempotency_records%' limit 1",Integer.class);
                assertThat(jdbc.queryForObject("select pg_cancel_backend(?)",Boolean.class,pid)).isTrue();
                assertThatThrownBy(()->waiter.get(15,TimeUnit.SECONDS)).isInstanceOf(ExecutionException.class);
            }finally{release.countDown();}
            owner.get(15,TimeUnit.SECONDS);
            assertThat(jdbc.queryForObject("select count(*) from idempotency_records",Long.class)).isEqualTo(1);
        }
    }

    @Test void aRealDeadlockVictimRollsBackItsClaimWithoutAutomaticRetry() throws Exception {
        var users=new com.example.demo.fixture.user.UserFixtures(entityManager,transactionManager);
        Long first=users.user(),second=users.user();
        var barrier=new CyclicBarrier(2);var calls=new AtomicInteger();
        try(var pool=Executors.newFixedThreadPool(2)) {
            List<Future<?>> results=new ArrayList<>();
            for(int index=0;index<2;index++) {
                final int actor=index;
                results.add(pool.submit(()->run("deadlock-"+actor,1L,()->{},()->{
                    calls.incrementAndGet();
                    jdbc.update("update users set display_name=? where id=?","actor-"+actor,actor==0?first:second);
                    barrier.await(15,TimeUnit.SECONDS);
                    jdbc.update("update users set display_name=? where id=?","actor-"+actor,actor==0?second:first);
                    return snapshots.snapshot(204,null,Map.of());
                })));
            }
            int success=0,failed=0;
            for(var result:results){try{result.get(20,TimeUnit.SECONDS);success++;}catch(ExecutionException expected){failed++;assertThat(expected.getCause()).isInstanceOf(org.springframework.dao.DataAccessException.class);}}
            assertThat(success).isEqualTo(1);assertThat(failed).isEqualTo(1);assertThat(calls).hasValue(2);
            assertThat(jdbc.queryForObject("select count(*) from idempotency_records",Long.class)).isEqualTo(1);
            assertThat(jdbc.queryForList("select display_name from users where id in (?,?)",String.class,first,second)).allMatch(name->name.equals("actor-0")||name.equals("actor-1")).hasSize(2);
        }
    }

    private HttpResponseSnapshot run(String key,Long input,Runnable guard,Callable<HttpResponseSnapshot> action){
        return engine.execute(1L,ProtectedOperation.CHANGE_PASSWORD,List.of(key),Map.of("target",input),guard,action);
    }
    private void awaitWaiters(int expected) {
        long deadline=System.nanoTime()+TimeUnit.SECONDS.toNanos(15);
        while(System.nanoTime()<deadline) {
            Long n=jdbc.queryForObject("select count(*) from pg_stat_activity where datname=current_database() and wait_event_type='Lock' and query like '%idempotency_records%'",Long.class);
            if(n!=null && n>=expected)return;
            Thread.onSpinWait();
        }
        fail("Expected contenders did not reach PostgreSQL wait state");
    }
    private static void await(CountDownLatch latch){
        try{if(!latch.await(20,TimeUnit.SECONDS))throw new AssertionError("Test gate expired");}
        catch(InterruptedException e){Thread.currentThread().interrupt();throw new AssertionError(e);}
    }
}
