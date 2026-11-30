package com.trinhthanh.marketplace.notification.internal.config;

import org.springframework.boot.context.properties.ConfigurationProperties;
import org.springframework.boot.context.properties.bind.DefaultValue;

/** The address of the frontend, which the links in our emails point to (the Reset link, in a later ticket). */
@ConfigurationProperties("marketplace.frontend")
public record FrontendProperties(
        @DefaultValue("http://localhost:3000") String baseUrl) {

    public FrontendProperties {
        baseUrl = baseUrl.endsWith("/") ? baseUrl.substring(0, baseUrl.length() - 1) : baseUrl;
    }
}
