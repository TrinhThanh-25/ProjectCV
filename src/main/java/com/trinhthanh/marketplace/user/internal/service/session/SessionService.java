package com.trinhthanh.marketplace.user.internal.service.session;

import com.trinhthanh.marketplace.platform.AccessTokenApi;
import com.trinhthanh.marketplace.platform.IssuedAccessToken;
import com.trinhthanh.marketplace.shared.id.SessionId;
import com.trinhthanh.marketplace.shared.id.UserId;
import com.trinhthanh.marketplace.shared.security.Role;
import com.trinhthanh.marketplace.user.internal.entity.RefreshToken;
import com.trinhthanh.marketplace.user.internal.entity.Session;
import com.trinhthanh.marketplace.user.internal.repository.RefreshTokenRepository;
import com.trinhthanh.marketplace.user.internal.repository.SessionRepository;
import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.util.Set;
import java.util.UUID;
import org.jspecify.annotations.Nullable;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/**
 * The life of a Session: opening one, rotating its refresh token, revoking it, and clearing the dead ones. Each method
 * is one transaction. A method that detects reuse returns normally after revoking, so the revocation commits; the
 * caller turns the result into the error.
 */
@Service
public class SessionService {

    /** A Session lasts 30 days from its last use: each rotation gives it another 30 (security.md#refresh-token). */
    static final Duration LIFETIME = Duration.ofDays(30);

    private static final int USER_AGENT_MAX = 512;

    private final SessionRepository sessions;
    private final RefreshTokenRepository tokens;
    private final AccessTokenApi accessTokens;
    private final Clock clock;

    public SessionService(
            SessionRepository sessions, RefreshTokenRepository tokens, AccessTokenApi accessTokens, Clock clock) {
        this.sessions = sessions;
        this.tokens = tokens;
        this.accessTokens = accessTokens;
        this.clock = clock;
    }

    /** Opens a Session for the user and issues its first tokens. */
    @Transactional
    public IssuedTokens open(UserId userId, Set<Role> roles, @Nullable String userAgent) {
        Instant now = clock.instant();
        Session session = sessions.save(Session.open(userId.value(), truncate(userAgent), now, now.plus(LIFETIME)));
        return issue(userId, roles, session.getId());
    }

    private IssuedTokens issue(UserId userId, Set<Role> roles, UUID sessionId) {
        String refreshToken = RefreshTokens.generate();
        tokens.save(RefreshToken.issue(sessionId, RefreshTokens.hash(refreshToken)));
        IssuedAccessToken access = accessTokens.issue(userId, roles, new SessionId(sessionId));
        return new IssuedTokens(access.value(), access.expiresInSeconds(), refreshToken);
    }

    private static @Nullable String truncate(@Nullable String userAgent) {
        if (userAgent == null) {
            return null;
        }
        return userAgent.length() <= USER_AGENT_MAX ? userAgent : userAgent.substring(0, USER_AGENT_MAX);
    }
}
