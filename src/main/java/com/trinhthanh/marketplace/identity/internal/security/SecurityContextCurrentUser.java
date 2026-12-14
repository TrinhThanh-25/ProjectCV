package com.trinhthanh.marketplace.identity.internal.security;

import com.trinhthanh.marketplace.identity.api.CurrentUserApi;
import com.trinhthanh.marketplace.identity.api.Role;
import com.trinhthanh.marketplace.identity.id.SessionId;
import com.trinhthanh.marketplace.identity.id.UserId;
import java.util.Set;
import org.springframework.security.authentication.AuthenticationCredentialsNotFoundException;
import org.springframework.security.core.Authentication;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.stereotype.Component;

/**
 * The {@link CurrentUserApi} adapter (security.md#authorization). The only place outside the filter chain that reads the
 * security context. Asking for the caller when there is none is an authentication failure, so the request answers 401.
 */
@Component
public final class SecurityContextCurrentUser implements CurrentUserApi {

    @Override
    public UserId id() {
        return caller().userId();
    }

    @Override
    public Set<Role> roles() {
        return caller().roles();
    }

    @Override
    public SessionId sessionId() {
        return caller().sessionId();
    }

    private static AccessTokenAuthentication caller() {
        Authentication authentication = SecurityContextHolder.getContext().getAuthentication();
        if (authentication instanceof AccessTokenAuthentication caller) {
            return caller;
        }
        throw new AuthenticationCredentialsNotFoundException("No authenticated user");
    }
}
