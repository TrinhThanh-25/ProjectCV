package com.trinhthanh.marketplace.platform.internal.config.properties;

import org.springframework.boot.context.properties.ConfigurationProperties;
import org.springframework.boot.context.properties.bind.DefaultValue;
import org.springframework.util.unit.DataSize;

/** Request size limits (security.md#abuse-protection). Uploads go to S3 directly, so no API body is large. */
@ConfigurationProperties("marketplace.http")
public record HttpLimitsProperties(@DefaultValue("1MB") DataSize maxRequestBodySize) {}
