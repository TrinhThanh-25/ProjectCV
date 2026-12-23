package com.trinhthanh.marketplace.storefront.internal.service;

import com.trinhthanh.marketplace.inventory.event.StockChangedEvent;
import com.trinhthanh.marketplace.storefront.internal.repository.StockProjectionRepository;
import java.time.Clock;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.modulith.events.ApplicationModuleListener;
import org.springframework.stereotype.Service;

/** Keeps {@code storefront}'s quantities up to date from {@code inventory}'s snapshots, under the same newer-only rule. */
@Service
public class StockProjectionService {

    private static final Logger log = LoggerFactory.getLogger(StockProjectionService.class);

    private final StockProjectionRepository stocks;
    private final Clock clock;

    StockProjectionService(StockProjectionRepository stocks, Clock clock) {
        this.stocks = stocks;
        this.clock = clock;
    }

    @ApplicationModuleListener
    void on(StockChangedEvent event) {
        if (!stocks.upsert(event, clock.instant())) {
            log.debug(
                    "Stock {} snapshot version {} ignored: a newer or the same one is stored",
                    event.variantId(),
                    event.version());
        }
    }
}
