package com.trinhthanh.marketplace.order.internal.config;

import com.trinhthanh.marketplace.order.internal.config.properties.OrderProperties;
import com.trinhthanh.marketplace.order.internal.service.AutoCompleteAfter;
import com.trinhthanh.marketplace.order.internal.service.ShippingFee;
import com.trinhthanh.marketplace.shared.money.Money;
import org.springframework.boot.context.properties.EnableConfigurationProperties;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

/** Wires the {@code order} module's configuration into the values its services take. */
@Configuration(proxyBeanMethods = false)
@EnableConfigurationProperties(OrderProperties.class)
class OrderConfiguration {

    @Bean
    ShippingFee shippingFee(OrderProperties properties) {
        return new ShippingFee(new Money(properties.shippingFee(), Money.VND));
    }

    @Bean
    AutoCompleteAfter autoCompleteAfter(OrderProperties properties) {
        return new AutoCompleteAfter(properties.autoCompleteAfter());
    }
}
