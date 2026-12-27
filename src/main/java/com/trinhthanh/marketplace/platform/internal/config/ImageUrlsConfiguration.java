package com.trinhthanh.marketplace.platform.internal.config;

import com.trinhthanh.marketplace.platform.internal.config.properties.ImageProperties;
import com.trinhthanh.marketplace.shared.image.ImageUrls;
import org.springframework.boot.context.properties.EnableConfigurationProperties;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

/**
 * The one {@link ImageUrls} bean. Every module that embeds an Image uses it (ADR-0030), so it lives here and not in
 * {@code media}: a module that never loads {@code media} still gets it.
 */
@Configuration(proxyBeanMethods = false)
@EnableConfigurationProperties(ImageProperties.class)
class ImageUrlsConfiguration {

    @Bean
    ImageUrls imageUrls(ImageProperties properties) {
        return new ImageUrls(properties.publicBaseUrl());
    }
}
