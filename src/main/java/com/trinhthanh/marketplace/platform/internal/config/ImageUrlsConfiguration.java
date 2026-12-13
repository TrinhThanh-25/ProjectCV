package com.trinhthanh.marketplace.platform.internal.config;

import com.trinhthanh.marketplace.shared.image.ImageUrls;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

/**
 * The one {@link ImageUrls} bean. Every module that embeds an Image uses it (ADR-0030), so it lives here and not in
 * {@code media}: a module that never loads {@code media} still gets it.
 */
@Configuration(proxyBeanMethods = false)
class ImageUrlsConfiguration {

    @Bean
    ImageUrls imageUrls(@Value("${marketplace.media.public-base-url}") String publicBaseUrl) {
        return new ImageUrls(publicBaseUrl);
    }
}
