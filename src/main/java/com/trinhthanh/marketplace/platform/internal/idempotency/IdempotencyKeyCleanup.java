package com.trinhthanh.marketplace.platform.internal.idempotency;

import com.trinhthanh.marketplace.platform.internal.repository.IdempotencyKeyRepository;
import java.time.Clock;
import java.time.OffsetDateTime;
import lombok.extern.slf4j.Slf4j;
import net.javacrumbs.shedlock.spring.annotation.SchedulerLock;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;

/** Deletes idempotency keys past their expiry, hourly, in one set-based statement (concurrency.md#scheduled-jobs). */
@Slf4j
@Component
public class IdempotencyKeyCleanup {

    private final IdempotencyKeyRepository keys;
    private final Clock clock;

    IdempotencyKeyCleanup(IdempotencyKeyRepository keys, Clock clock) {
        this.keys = keys;
        this.clock = clock;
    }

    @Scheduled(cron = "0 30 * * * *", zone = "UTC")
    @SchedulerLock(name = "platform-idempotency-key-cleanup", lockAtMostFor = "PT30M", lockAtLeastFor = "PT1M")
    public void scheduledRun() {
        log.info("Idempotency cleanup deleted {} expired keys", deleteExpired());
    }

    /** Deletes every key past its expiry. Returns how many went. */
    public int deleteExpired() {
        return keys.deleteExpired(OffsetDateTime.now(clock));
    }
}
