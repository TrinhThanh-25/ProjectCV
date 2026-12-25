package com.trinhthanh.marketplace.storefront.internal.service;

import com.trinhthanh.marketplace.review.event.ProductRatingChangedEvent;
import com.trinhthanh.marketplace.storefront.internal.repository.ProductProjectionRepository;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.modulith.events.ApplicationModuleListener;
import org.springframework.stereotype.Service;

/** Keeps the Product's rating up to date from {@code review}'s snapshots, under the same newer-only rule. */
@Service
public class RatingProjectionService {

    private static final Logger log = LoggerFactory.getLogger(RatingProjectionService.class);

    private final ProductProjectionRepository products;

    RatingProjectionService(ProductProjectionRepository products) {
        this.products = products;
    }

    @ApplicationModuleListener
    void on(ProductRatingChangedEvent event) {
        if (!products.applyRating(event)) {
            log.debug(
                    "Product {} rating snapshot version {} ignored: a newer or the same one is stored",
                    event.productId(),
                    event.version());
        }
    }
}
