package com.trinhthanh.marketplace.platform.internal.security;

import java.util.Optional;
import java.util.UUID;
import org.springframework.data.domain.AuditorAware;
import org.springframework.security.core.Authentication;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.stereotype.Component;

/**
 * The user behind a change, for {@code created_by} and {@code updated_by} (persistence.md#tables-and-columns). Empty
 * when nobody is signed in, such as a registration or a scheduled job.
 */
@Component
public final class SecurityContextAuditorAware implements AuditorAware<UUID> {

    @Override
    public Optional<UUID> getCurrentAuditor() {
        Authentication authentication = SecurityContextHolder.getContext().getAuthentication();
        if (authentication instanceof AccessTokenAuthentication caller) {
            return Optional.of(caller.userId().value());
        }
        return Optional.empty();
    }
}
