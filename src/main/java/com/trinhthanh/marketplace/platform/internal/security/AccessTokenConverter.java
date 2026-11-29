package com.trinhthanh.marketplace.platform.internal.security;

import com.trinhthanh.marketplace.shared.id.UserId;
import com.trinhthanh.marketplace.shared.security.Role;
import java.util.EnumSet;
import java.util.Set;
import java.util.UUID;
import org.springframework.core.convert.converter.Converter;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.security.oauth2.server.resource.InvalidBearerTokenException;

/**
 * Turns a verified JWT into the caller. The contract {@code user} issues tokens against: {@code sub} is the user's
 * UUID, and {@code roles} is an array of {@link Role} names without a {@code ROLE_} prefix. An absent {@code roles}
 * means no roles. Anything else is a malformed token and so a 401.
 */
public final class AccessTokenConverter implements Converter<Jwt, AccessTokenAuthentication> {

    static final String ROLES_CLAIM = "roles";

    @Override
    public AccessTokenAuthentication convert(Jwt jwt) {
        return new AccessTokenAuthentication(jwt, userId(jwt), roles(jwt));
    }

    private static UserId userId(Jwt jwt) {
        String subject = jwt.getSubject();
        if (subject == null) {
            throw invalid("The token has no subject");
        }
        try {
            return new UserId(UUID.fromString(subject));
        } catch (IllegalArgumentException e) {
            throw invalid("The token subject is not a user ID");
        }
    }

    private static Set<Role> roles(Jwt jwt) {
        Object claim = jwt.getClaims().get(ROLES_CLAIM);
        if (claim == null) {
            return Set.of();
        }
        if (!(claim instanceof Iterable<?> names)) {
            throw invalid("The roles claim is not an array");
        }
        Set<Role> roles = EnumSet.noneOf(Role.class);
        for (Object name : names) {
            if (!(name instanceof String text)) {
                throw invalid("The roles claim holds a non-string value");
            }
            try {
                roles.add(Role.valueOf(text));
            } catch (IllegalArgumentException e) {
                throw invalid("The roles claim holds an unknown role");
            }
        }
        return roles;
    }

    private static InvalidBearerTokenException invalid(String message) {
        return new InvalidBearerTokenException(message);
    }
}
