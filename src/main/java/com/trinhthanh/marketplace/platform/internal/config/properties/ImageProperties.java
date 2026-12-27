package com.trinhthanh.marketplace.platform.internal.config.properties;

import jakarta.validation.constraints.NotBlank;
import org.springframework.boot.context.properties.ConfigurationProperties;
import org.springframework.validation.annotation.Validated;

/**
 * Where Images are served publicly (ADR-0030).
 *
 * @param publicBaseUrl where {@code images/} is served publicly: CloudFront in {@code prod}, MinIO elsewhere
 */
@Validated
@ConfigurationProperties("marketplace.images")
public record ImageProperties(@NotBlank String publicBaseUrl) {}
