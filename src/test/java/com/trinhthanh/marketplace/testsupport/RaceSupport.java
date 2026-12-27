package com.trinhthanh.marketplace.testsupport;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.concurrent.Callable;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.ExecutionException;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.Future;

/**
 * Runs the competing requests of a race test on a shared start barrier (testing.md#required-tests). Every task is
 * parked at the barrier before any is released, so the losing interleaving really happens.
 */
public final class RaceSupport {

    private RaceSupport() {}

    /**
     * Runs {@code attempts} copies of {@code task} at the same moment and returns their results in submission order,
     * after every one has finished. A task that throws fails the race with that exception as the cause.
     */
    public static <T> List<T> raceAll(int attempts, Callable<T> task) throws InterruptedException, ExecutionException {
        return raceAll(Collections.nCopies(attempts, task));
    }

    /** As {@link #raceAll(int, Callable)}, for competing requests that are not identical. */
    public static <T> List<T> raceAll(List<? extends Callable<T>> tasks)
            throws InterruptedException, ExecutionException {
        ExecutorService pool = Executors.newFixedThreadPool(tasks.size());
        try {
            CountDownLatch ready = new CountDownLatch(tasks.size());
            CountDownLatch start = new CountDownLatch(1);
            List<Future<T>> futures = new ArrayList<>();
            for (Callable<T> task : tasks) {
                futures.add(pool.submit(() -> {
                    ready.countDown();
                    start.await();
                    return task.call();
                }));
            }
            ready.await();
            start.countDown();
            List<T> results = new ArrayList<>();
            for (Future<T> future : futures) {
                results.add(future.get());
            }
            return results;
        } finally {
            pool.shutdownNow();
        }
    }
}
