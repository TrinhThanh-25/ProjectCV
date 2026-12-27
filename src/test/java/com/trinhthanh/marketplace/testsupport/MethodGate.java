package com.trinhthanh.marketplace.testsupport;

import java.util.Arrays;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.atomic.AtomicBoolean;
import java.util.function.Predicate;
import org.awaitility.Awaitility;
import org.jspecify.annotations.Nullable;
import org.mockito.invocation.InvocationOnMock;
import org.mockito.stubbing.Answer;
import org.springframework.jdbc.core.JdbcTemplate;

/**
 * A test-only seam for a {@code @MockitoSpyBean} collaborator: parks the first matching call of one method, before or
 * after the real method has run, until the test releases it. The spy only waits (or, when told, throws once released):
 * it never changes a result. Use {@code doAnswer(gate.answer()).when(spy).method(...)}.
 */
public final class MethodGate {

    private static final long WAIT_SECONDS = 20;

    private final boolean afterRealCall;
    private final Predicate<InvocationOnMock> when;
    private final CountDownLatch arrived = new CountDownLatch(1);
    private final CountDownLatch release = new CountDownLatch(1);
    private final AtomicBoolean taken = new AtomicBoolean();
    private @Nullable RuntimeException failOnRelease;

    private MethodGate(boolean afterRealCall, Predicate<InvocationOnMock> when) {
        this.afterRealCall = afterRealCall;
        this.when = when;
    }

    /** Parks the first matching call after its real method ran: its writes (and row locks) are held, uncommitted. */
    public static MethodGate pauseAfter(Predicate<InvocationOnMock> when) {
        return new MethodGate(true, when);
    }

    public static MethodGate pauseAfter() {
        return pauseAfter(call -> true);
    }

    /** Parks the first matching call before its real method runs. */
    public static MethodGate pauseBefore(Predicate<InvocationOnMock> when) {
        return new MethodGate(false, when);
    }

    /** When released, the parked call throws {@code failure} instead of returning, so its transaction rolls back. */
    public MethodGate thenFail(RuntimeException failure) {
        this.failOnRelease = failure;
        return this;
    }

    /** A call made (somewhere up the stack) from a class whose name ends with {@code simpleName}. */
    public static Predicate<InvocationOnMock> calledFrom(String simpleName) {
        return call -> Arrays.stream(Thread.currentThread().getStackTrace())
                .anyMatch(frame -> frame.getClassName().endsWith(simpleName));
    }

    public static Predicate<InvocationOnMock> argumentIs(int index, Object expected) {
        return call -> expected.equals(call.getArgument(index));
    }

    /** Runs the real method, then throws: the work it did is in the transaction, which then rolls back. */
    public static Answer<Object> throwAfterRealCall(RuntimeException failure) {
        return call -> {
            call.callRealMethod();
            throw failure;
        };
    }

    public Answer<Object> answer() {
        return call -> {
            if (!afterRealCall) {
                park(call);
            }
            Object result = call.callRealMethod();
            if (afterRealCall) {
                park(call);
            }
            return result;
        };
    }

    private void park(InvocationOnMock call) throws InterruptedException {
        if (when.test(call) && taken.compareAndSet(false, true)) {
            arrived.countDown();
            if (!release.await(WAIT_SECONDS, TimeUnit.SECONDS)) {
                throw new IllegalStateException("The gate was never released");
            }
            if (failOnRelease != null) {
                throw failOnRelease;
            }
        }
    }

    /** Blocks until a call is parked. Fails the test when none arrives. */
    public void awaitParked() throws InterruptedException {
        if (!arrived.await(WAIT_SECONDS, TimeUnit.SECONDS)) {
            throw new IllegalStateException("No call reached the gate");
        }
    }

    public boolean isParked() {
        return arrived.getCount() == 0 && release.getCount() > 0;
    }

    public void release() {
        release.countDown();
    }

    /** Waits until some database session is blocked on a lock: the competing transaction is really waiting. */
    public static void awaitBlockedOnLock(JdbcTemplate jdbc) {
        awaitBlockedOnLocks(jdbc, 1);
    }

    /** Waits until at least {@code sessions} database sessions are blocked on a lock. */
    public static void awaitBlockedOnLocks(JdbcTemplate jdbc, int sessions) {
        Awaitility.await().atMost(java.time.Duration.ofSeconds(15)).until(() -> {
            Integer waiting = jdbc.queryForObject(
                    "select count(*) from pg_stat_activity where wait_event_type = 'Lock'", Integer.class);
            return waiting != null && waiting >= sessions;
        });
    }
}
