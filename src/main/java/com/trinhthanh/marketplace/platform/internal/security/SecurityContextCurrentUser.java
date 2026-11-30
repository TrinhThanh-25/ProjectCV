package com.trinhthanh.marketplace.platform.internal.security;

import com.trinhthanh.marketplace.shared.id.SessionId;
import com.trinhthanh.marketplace.shared.id.UserId;
import com.trinhthanh.marketplace.shared.security.CurrentUser;
import com.trinhthanh.marketplace.shared.security.Role;
import java.util.Set;
import org.springframework.security.authentication.AuthenticationCredentialsNotFoundException;
import org.springframework.security.core.Authentication;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.stereotype.Component;

/**
 * The {@link CurrentUser} adapter (security.md#authorization). The only place outside the filter chain that reads the
 * security context. Asking for the caller when there is none is an authentication failure, so the request answers 401.
 */
@Component
public final class SecurityContextCurrentUser implements CurrentUser {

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
