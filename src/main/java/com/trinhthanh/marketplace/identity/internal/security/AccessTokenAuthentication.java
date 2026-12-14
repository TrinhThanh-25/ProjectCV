package com.trinhthanh.marketplace.identity.internal.security;

import com.trinhthanh.marketplace.identity.api.Role;
import com.trinhthanh.marketplace.identity.id.SessionId;
import com.trinhthanh.marketplace.identity.id.UserId;
import java.util.Map;
import java.util.Set;
import org.springframework.security.core.authority.SimpleGrantedAuthority;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.security.oauth2.server.resource.authentication.AbstractOAuth2TokenAuthenticationToken;

/** The authenticated caller of a verified access token. Its roles are also granted as {@code ROLE_<name>}. */
public final class AccessTokenAuthentication extends AbstractOAuth2TokenAuthenticationToken<Jwt> {

    private static final long serialVersionUID = 1L;

    private final UserId userId;
    private final Set<Role> roles;
    private final SessionId sessionId;

    public AccessTokenAuthentication(Jwt token, UserId userId, Set<Role> roles, SessionId sessionId) {
        super(
                token,
                userId,
                token,
                roles.stream()
                        .map(role -> new SimpleGrantedAuthority("ROLE_" + role.name()))
                        .toList());
        this.userId = userId;
        this.roles = Set.copyOf(roles);
        this.sessionId = sessionId;
        setAuthenticated(true);
    }

    public UserId userId() {
        return userId;
    }

    public Set<Role> roles() {
        return roles;
    }

    public SessionId sessionId() {
        return sessionId;
    }

    @Override
    public Map<String, Object> getTokenAttributes() {
        return getToken().getClaims();
    }

    @Override
    public String getName() {
        return userId.value().toString();
    }
}
