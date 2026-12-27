package com.trinhthanh.marketplace.notification.internal.config.properties;

import org.springframework.boot.context.properties.ConfigurationProperties;
import org.springframework.boot.context.properties.bind.DefaultValue;

/** Where our emails come from. The SMTP server itself is Spring's {@code spring.mail.*}. */
@ConfigurationProperties("marketplace.mail")
public record MailProperties(
        @DefaultValue("no-reply@localhost") String from) {}
