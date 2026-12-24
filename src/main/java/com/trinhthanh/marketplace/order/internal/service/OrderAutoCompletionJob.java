package com.trinhthanh.marketplace.order.internal.service;

import com.trinhthanh.marketplace.order.internal.entity.enums.OrderStatus;
import com.trinhthanh.marketplace.order.internal.repository.OrderRepository;
import java.time.Clock;
import java.util.List;
import java.util.UUID;
import lombok.extern.slf4j.Slf4j;
import net.javacrumbs.shedlock.spring.annotation.SchedulerLock;
import org.springframework.data.domain.Limit;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;

/**
 * Auto-completion: completes Shipped Orders the Buyer hasn't confirmed after {@code auto-complete-after}, hourly under
 * ShedLock. It reads the IDs without a row lock; each Order then completes in its own transaction, and the status guard
 * settles any race with a Buyer's confirm receipt (concurrency.md#scheduled-jobs).
 */
@Slf4j
@Component
public class OrderAutoCompletionJob {

    static final int BATCH_SIZE = 100;

    private final OrderRepository orders;
    private final BuyerOrderTransitionService transitions;
    private final AutoCompleteAfter autoCompleteAfter;
    private final Clock clock;

    OrderAutoCompletionJob(
            OrderRepository orders,
            BuyerOrderTransitionService transitions,
            AutoCompleteAfter autoCompleteAfter,
            Clock clock) {
        this.orders = orders;
        this.transitions = transitions;
        this.autoCompleteAfter = autoCompleteAfter;
        this.clock = clock;
    }

    @Scheduled(cron = "0 15 * * * *", zone = "UTC")
    @SchedulerLock(name = "order-auto-completion", lockAtMostFor = "PT30M", lockAtLeastFor = "PT1M")
    public void scheduledRun() {
        log.info("Auto-completion completed {} Orders", run());
    }

    /** Completes up to {@value #BATCH_SIZE} due Orders. Returns how many this run completed. */
    public int run() {
        List<UUID> due = orders.findIdsShippedUpTo(
                OrderStatus.SHIPPED, clock.instant().minus(autoCompleteAfter.value()), Limit.of(BATCH_SIZE));
        int completed = 0;
        for (UUID id : due) {
            try {
                if (transitions.autoComplete(id)) {
                    completed++;
                }
            } catch (RuntimeException e) {
                log.error("Auto-completion of Order {} failed", id, e);
            }
        }
        return completed;
    }
}
