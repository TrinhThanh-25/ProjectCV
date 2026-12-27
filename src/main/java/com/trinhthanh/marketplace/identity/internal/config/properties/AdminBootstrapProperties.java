package com.trinhthanh.marketplace.identity.internal.config.properties;

import java.util.List;
import org.springframework.boot.context.properties.ConfigurationProperties;

/** {@code marketplace.admin.bootstrap-emails}: the emails that become Admins once verified (security.md#authorization). */
@ConfigurationProperties("marketplace.admin")
public record AdminBootstrapProperties(List<String> bootstrapEmails) {

    public AdminBootstrapProperties {
        bootstrapEmails = bootstrapEmails == null ? List.of() : List.copyOf(bootstrapEmails);
    }
}
