package com.trinhthanh.marketplace.order.internal.config.properties;

import java.math.BigDecimal;
import org.springframework.boot.context.properties.ConfigurationProperties;
import org.springframework.boot.context.properties.bind.DefaultValue;

/**
 * Configuration of the {@code order} module.
 *
 * @param shippingFee the flat fee in VND added to every Order of a Checkout
 */
@ConfigurationProperties("marketplace.order")
public record OrderProperties(@DefaultValue("30000") BigDecimal shippingFee) {

    public OrderProperties {
        if (shippingFee.signum() < 0) {
            throw new IllegalArgumentException("marketplace.order.shipping-fee must not be negative");
        }
    }
}
