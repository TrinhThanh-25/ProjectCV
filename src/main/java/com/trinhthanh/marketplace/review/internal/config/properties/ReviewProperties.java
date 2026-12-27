package com.trinhthanh.marketplace.review.internal.config.properties;

import java.time.Duration;
import org.springframework.boot.context.properties.ConfigurationProperties;
import org.springframework.boot.context.properties.bind.DefaultValue;

/**
 * Configuration of the {@code review} module.
 *
 * @param window how long after an Order's completion its Order items can be reviewed (the Review window)
 */
@ConfigurationProperties("marketplace.review")
public record ReviewProperties(@DefaultValue("P30D") Duration window) {

    public ReviewProperties {
        if (window.isNegative() || window.isZero()) {
            throw new IllegalArgumentException("marketplace.review.window must be positive");
        }
    }
}
