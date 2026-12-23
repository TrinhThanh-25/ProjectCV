package com.trinhthanh.marketplace.storefront.internal.service;

import com.trinhthanh.marketplace.shop.event.ShopChangedEvent;
import com.trinhthanh.marketplace.storefront.internal.repository.ShopProjectionRepository;
import java.time.Clock;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.modulith.events.ApplicationModuleListener;
import org.springframework.stereotype.Service;

/** Keeps {@code storefront}'s Shops up to date from {@code shop}'s snapshots, under the same newer-only rule. */
@Service
public class ShopProjectionService {

    private static final Logger log = LoggerFactory.getLogger(ShopProjectionService.class);

    private final ShopProjectionRepository shops;
    private final Clock clock;

    ShopProjectionService(ShopProjectionRepository shops, Clock clock) {
        this.shops = shops;
        this.clock = clock;
    }

    @ApplicationModuleListener
    void on(ShopChangedEvent event) {
        if (!shops.upsert(event, clock.instant())) {
            log.debug(
                    "Shop {} snapshot version {} ignored: a newer or the same one is stored",
                    event.shopId(),
                    event.version());
        }
    }
}
