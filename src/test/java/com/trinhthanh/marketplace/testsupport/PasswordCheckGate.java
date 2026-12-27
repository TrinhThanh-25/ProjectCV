package com.trinhthanh.marketplace.testsupport;

import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.doAnswer;

import java.util.concurrent.CountDownLatch;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.atomic.AtomicReference;
import org.springframework.security.crypto.password.PasswordEncoder;

/**
 * Pauses callers of {@code PasswordEncoder.matches} after the real check has run, to hold a request in the window
 * between "password verified" and "state written". The spy only waits: it never changes a result. Install it on a
 * {@code @MockitoSpyBean PasswordEncoder}, then {@link #arm} for the raw password whose check should pause.
 */
public final class PasswordCheckGate {

    private static final long WAIT_SECONDS = 20;

    /** One armed pause: the first {@code matches} of {@code rawPassword} parks until {@link #release}. */
    public static final class Pause {
        private final String rawPassword;
        private final CountDownLatch arrived = new CountDownLatch(1);
        private final CountDownLatch release = new CountDownLatch(1);
        private final AtomicReference<Thread> taken = new AtomicReference<>();

        private Pause(String rawPassword) {
            this.rawPassword = rawPassword;
        }

        /** Blocks until a request is parked in the window. Fails the test if none arrives. */
        public void awaitParked() throws InterruptedException {
            if (!arrived.await(WAIT_SECONDS, TimeUnit.SECONDS)) {
                throw new IllegalStateException("No request reached the pause for the armed password");
            }
        }

        public void release() {
            release.countDown();
        }
    }

    private final AtomicReference<Pause> armed = new AtomicReference<>();

    public PasswordCheckGate(PasswordEncoder spy) {
        doAnswer(invocation -> {
                    boolean result = (boolean) invocation.callRealMethod();
                    Pause pause = armed.get();
                    if (pause != null
                            && pause.rawPassword.contentEquals((CharSequence) invocation.getArgument(0))
                            && pause.taken.compareAndSet(null, Thread.currentThread())) {
                        pause.arrived.countDown();
                        if (!pause.release.await(WAIT_SECONDS, TimeUnit.SECONDS)) {
                            throw new IllegalStateException("The pause was never released");
                        }
                    }
                    return result;
                })
                .when(spy)
                .matches(any(), any());
    }

    /** Parks the next check of {@code rawPassword}. */
    public Pause arm(String rawPassword) {
        Pause pause = new Pause(rawPassword);
        armed.set(pause);
        return pause;
    }

    public void disarm() {
        Pause pause = armed.getAndSet(null);
        if (pause != null) {
            pause.release();
        }
    }
}
