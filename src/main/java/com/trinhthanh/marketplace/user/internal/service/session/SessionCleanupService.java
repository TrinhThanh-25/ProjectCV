package com.trinhthanh.marketplace.user.internal.service.session;

import java.time.Clock;
import java.time.Duration;
import java.util.function.IntUnaryOperator;
import lombok.extern.slf4j.Slf4j;
import net.javacrumbs.shedlock.spring.annotation.SchedulerLock;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Service;

/**
 * The daily job that deletes Sessions that can no longer be used: expired, or revoked more than 30 days ago, with their
 * refresh tokens. A Session revoked more recently stays, even past its expiry, because reuse detection still needs its
 * tokens.
 * It runs under a ShedLock lock, and deletes in batches that skip rows another instance holds
 * (concurrency.md#scheduled-jobs).
 */
@Slf4j
@Service
public class SessionCleanupService {

    static final Duration REVOKED_RETENTION = Duration.ofDays(30);
    private static final int BATCH_SIZE = 500;

    private final SessionService sessions;
    private final Clock clock;

    public SessionCleanupService(SessionService sessions, Clock clock) {
        this.sessions = sessions;
        this.clock = clock;
    }

    @Scheduled(cron = "0 30 3 * * *", zone = "UTC")
    @SchedulerLock(name = "identity-session-cleanup", lockAtMostFor = "PT30M", lockAtLeastFor = "PT1M")
    public void scheduledRun() {
        log.info("Session cleanup deleted {} sessions", deleteUnusableSessions());
    }

    /** Runs one batch at a time, each its own transaction, until a batch comes back short. */
    private static int deleteInBatches(IntUnaryOperator batch) {
        int total = 0;
        int deleted;
        do {
            deleted = batch.applyAsInt(BATCH_SIZE);
            total += deleted;
        } while (deleted == BATCH_SIZE);
        return total;
    }

    /** Deletes every Session that can no longer be used, a batch at a time. Returns how many went. */
    public int deleteUnusableSessions() {
        var revokedBefore = clock.instant().minus(REVOKED_RETENTION);
        return deleteInBatches(size -> sessions.deleteUnusableBatch(revokedBefore, size));
    }
}
