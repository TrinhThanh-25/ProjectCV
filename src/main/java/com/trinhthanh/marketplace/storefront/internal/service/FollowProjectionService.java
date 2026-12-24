package com.trinhthanh.marketplace.storefront.internal.service;

import com.trinhthanh.marketplace.engagement.event.FollowChangedEvent;
import com.trinhthanh.marketplace.storefront.internal.repository.FollowProjectionRepository;
import java.time.Clock;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.modulith.events.ApplicationModuleListener;
import org.springframework.stereotype.Service;

/** Keeps {@code storefront}'s Follows up to date from {@code engagement}'s snapshots, under the same newer-only rule. */
@Service
public class FollowProjectionService {

    private static final Logger log = LoggerFactory.getLogger(FollowProjectionService.class);

    private final FollowProjectionRepository follows;
    private final Clock clock;

    FollowProjectionService(FollowProjectionRepository follows, Clock clock) {
        this.follows = follows;
        this.clock = clock;
    }

    @ApplicationModuleListener
    void on(FollowChangedEvent event) {
        if (!follows.upsert(event, clock.instant())) {
            log.debug(
                    "Follow of Shop {} by User {} snapshot version {} ignored: a newer or the same one is stored",
                    event.shopId().value(),
                    event.userId().value(),
                    event.version());
        }
    }
}
