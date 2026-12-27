package com.trinhthanh.marketplace.storefront.internal.service;

import com.trinhthanh.marketplace.catalog.event.ProductChangedEvent;
import com.trinhthanh.marketplace.storefront.internal.repository.ProductProjectionRepository;
import java.time.Clock;
import java.time.Instant;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.modulith.events.ApplicationModuleListener;
import org.springframework.stereotype.Service;

/**
 * Keeps {@code storefront}'s Products up to date from {@code catalog}'s snapshots. Delivery is at least once and
 * unordered: a snapshot applies only if it is newer than the stored one, and then replaces the Product's child rows in
 * the same transaction (the listener is the writer, transactions.md).
 */
@Service
public class ProductProjectionService {

    private static final Logger log = LoggerFactory.getLogger(ProductProjectionService.class);

    private final ProductProjectionRepository products;
    private final Clock clock;

    ProductProjectionService(ProductProjectionRepository products, Clock clock) {
        this.products = products;
        this.clock = clock;
    }

    @ApplicationModuleListener
    void on(ProductChangedEvent event) {
        Instant now = clock.instant();
        if (!products.upsert(event, now)) {
            log.debug(
                    "Product {} snapshot version {} ignored: a newer or the same one is stored",
                    event.productId(),
                    event.version());
            return;
        }
        products.replaceChildren(event, now);
    }
}
