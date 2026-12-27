package com.trinhthanh.marketplace.order.internal.config.properties;

import java.math.BigDecimal;
import java.time.Duration;
import org.springframework.boot.context.properties.ConfigurationProperties;
import org.springframework.boot.context.properties.bind.DefaultValue;

/**
 * Configuration of the {@code order} module.
 *
 * @param shippingFee the flat fee in VND added to every Order of a Checkout
 * @param autoCompleteAfter how long after Shipping an unconfirmed Order is completed by the platform
 */
@ConfigurationProperties("marketplace.order")
public record OrderProperties(
        @DefaultValue("30000") BigDecimal shippingFee,
        @DefaultValue("P7D") Duration autoCompleteAfter) {

    public OrderProperties {
        if (shippingFee.signum() < 0) {
            throw new IllegalArgumentException("marketplace.order.shipping-fee must not be negative");
        }
        if (autoCompleteAfter.isNegative() || autoCompleteAfter.isZero()) {
            throw new IllegalArgumentException("marketplace.order.auto-complete-after must be positive");
        }
    }
}
