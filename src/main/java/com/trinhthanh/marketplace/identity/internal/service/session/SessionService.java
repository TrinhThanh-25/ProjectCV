package com.trinhthanh.marketplace.identity.internal.service.session;

import com.trinhthanh.marketplace.identity.api.Role;
import com.trinhthanh.marketplace.identity.exception.IdentityErrorCode;
import com.trinhthanh.marketplace.identity.id.SessionId;
import com.trinhthanh.marketplace.identity.id.UserId;
import com.trinhthanh.marketplace.identity.internal.entity.RefreshToken;
import com.trinhthanh.marketplace.identity.internal.entity.Session;
import com.trinhthanh.marketplace.identity.internal.entity.User;
import com.trinhthanh.marketplace.identity.internal.repository.RefreshTokenRepository;
import com.trinhthanh.marketplace.identity.internal.repository.SessionRepository;
import com.trinhthanh.marketplace.identity.internal.repository.UserRepository;
import com.trinhthanh.marketplace.identity.internal.security.IssuedAccessToken;
import com.trinhthanh.marketplace.identity.internal.security.JwtAccessTokenIssuer;
import com.trinhthanh.marketplace.identity.internal.service.OpaqueTokens;
import com.trinhthanh.marketplace.shared.error.DomainException;
import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.util.List;
import java.util.Optional;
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
    private final UserRepository users;
    private final JwtAccessTokenIssuer accessTokens;
    private final Clock clock;

    public SessionService(
            SessionRepository sessions,
            RefreshTokenRepository tokens,
            UserRepository users,
            JwtAccessTokenIssuer accessTokens,
            Clock clock) {
        this.sessions = sessions;
        this.tokens = tokens;
        this.users = users;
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

    /** The Session a refresh token belongs to, if the token is known. Lets the caller rate-limit per Session. */
    @Transactional(readOnly = true)
    public Optional<SessionId> sessionOfToken(String rawToken) {
        return tokens.findByTokenHash(OpaqueTokens.hash(rawToken)).map(token -> new SessionId(token.getSessionId()));
    }

    /**
     * Swaps a refresh token for a new pair. Empty when the token is unknown, or its Session is revoked or expired, or
     * the token was already used. A used token revokes the whole Session: there is no grace window.
     */
    @Transactional
    public Optional<IssuedTokens> rotate(String rawToken) {
        Instant now = clock.instant();
        Optional<RefreshToken> found = tokens.findByTokenHash(OpaqueTokens.hash(rawToken));
        if (found.isEmpty()) {
            return Optional.empty();
        }
        UUID tokenId = found.get().getId();
        UUID sessionId = found.get().getSessionId();
        Optional<Session> session = sessions.findById(sessionId);
        if (session.isEmpty()
                || session.get().getRevokedAt() != null
                || !session.get().getExpiresAt().isAfter(now)) {
            return Optional.empty();
        }
        UUID userId = session.get().getUserId();
        // Of two requests with one token, exactly one gets a row here. The other is reuse.
        if (tokens.markUsed(tokenId, now) == 0) {
            // Zero rows is also a token a reissue deleted meanwhile (the update waited on its delete). Only a token
            // that
            // is still there, used, is reuse; a replaced one must not revoke the live Session.
            if (tokens.existsById(tokenId)) {
                sessions.revoke(sessionId, now);
            }
            return Optional.empty();
        }
        Optional<User> user = users.findWithRolesById(userId);
        if (user.isEmpty()) {
            return Optional.empty();
        }
        // Zero rows: a Suspension or a logout revoked the Session after the check above.
        if (user.get().isSuspended() || sessions.slide(sessionId, now, now.plus(LIFETIME)) == 0) {
            return Optional.empty();
        }
        return Optional.of(issue(new UserId(userId), user.get().roles(), sessionId));
    }

    /**
     * Issues new tokens for the caller's own Session after its roles changed. The Session's unused Refresh tokens are
     * deleted, not marked used, so a client still holding one fails without triggering reuse detection. The expiry does
     * not slide. Throws the 401 of a refresh when the Session is not the User's, or is revoked or expired.
     */
    @Transactional
    public IssuedTokens reissue(UserId userId, SessionId sessionId) {
        Instant now = clock.instant();
        Session session = sessions.findById(sessionId.value())
                .filter(s -> s.getUserId().equals(userId.value())
                        && s.getRevokedAt() == null
                        && s.getExpiresAt().isAfter(now))
                .orElseThrow(() -> new DomainException(IdentityErrorCode.IDENTITY_REFRESH_TOKEN_INVALID));
        tokens.deleteUnusedBySession(session.getId());
        User user = users.findWithRolesById(userId.value())
                .orElseThrow(() -> new DomainException(IdentityErrorCode.IDENTITY_REFRESH_TOKEN_INVALID));
        return issue(userId, user.roles(), session.getId());
    }

    /** Revokes a Session. Revoking one that is already revoked changes nothing. */
    @Transactional
    public void revoke(SessionId sessionId) {
        sessions.revoke(sessionId.value(), clock.instant());
    }

    /** Revokes every Session of the user, so none of their devices can refresh. */
    @Transactional
    public void revokeAll(UserId userId) {
        sessions.revokeAll(userId.value(), clock.instant());
    }

    /** Revokes one of the user's own active Sessions. False when it is unknown, someone else's or already over. */
    @Transactional
    public boolean revokeOwned(UserId userId, SessionId sessionId) {
        return sessions.revokeOwned(sessionId.value(), userId.value(), clock.instant()) > 0;
    }

    /** Revokes every Session of the user except {@code keep}. */
    @Transactional
    public void revokeAllExcept(UserId userId, SessionId keep) {
        sessions.revokeAllExcept(userId.value(), keep.value(), clock.instant());
    }

    /** Deletes one batch of Sessions that can no longer be used. Returns how many went. */
    @Transactional
    public int deleteUnusableBatch(Instant revokedBefore, int batchSize) {
        List<UUID> ids = sessions.claimDeletable(clock.instant(), revokedBefore, batchSize);
        if (ids.isEmpty()) {
            return 0;
        }
        return sessions.deleteByIds(ids);
    }

    private IssuedTokens issue(UserId userId, Set<Role> roles, UUID sessionId) {
        String refreshToken = OpaqueTokens.generate();
        tokens.save(RefreshToken.issue(sessionId, OpaqueTokens.hash(refreshToken)));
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
