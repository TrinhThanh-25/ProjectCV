package com.trinhthanh.marketplace.platform.internal.security;

import java.util.Optional;
import java.util.UUID;
import org.springframework.data.domain.AuditorAware;
import org.springframework.security.core.Authentication;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.security.oauth2.server.resource.authentication.AbstractOAuth2TokenAuthenticationToken;
import org.springframework.stereotype.Component;

/**
 * The user behind a change, for {@code created_by} and {@code updated_by} (persistence.md#tables-and-columns). Read
 * from the {@code sub} claim of the verified access token, so {@code platform} knows no account type. Empty when
 * nobody is signed in, such as a registration or a scheduled job.
 */
@Component
public final class SecurityContextAuditorAware implements AuditorAware<UUID> {

    @Override
    public Optional<UUID> getCurrentAuditor() {
        Authentication authentication = SecurityContextHolder.getContext().getAuthentication();
        if (authentication instanceof AbstractOAuth2TokenAuthenticationToken<?> caller
                && caller.getToken() instanceof Jwt jwt) {
            String subject = jwt.getSubject();
            if (subject != null) {
                try {
                    return Optional.of(UUID.fromString(subject));
                } catch (IllegalArgumentException e) {
                    // A token that identity did not issue has no User to audit; the column stays empty.
                    return Optional.empty();
                }
            }
        }
        return Optional.empty();
    }
}
