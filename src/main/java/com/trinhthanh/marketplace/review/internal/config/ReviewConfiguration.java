package com.trinhthanh.marketplace.review.internal.config;

import com.trinhthanh.marketplace.review.internal.config.properties.ReviewProperties;
import com.trinhthanh.marketplace.review.internal.service.ReviewWindow;
import org.springframework.boot.context.properties.EnableConfigurationProperties;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

/** Wires the {@code review} module's configuration into the values its services take. */
@Configuration(proxyBeanMethods = false)
@EnableConfigurationProperties(ReviewProperties.class)
class ReviewConfiguration {

    @Bean
    ReviewWindow reviewWindow(ReviewProperties properties) {
        return new ReviewWindow(properties.window());
    }
}
