package com.trinhthanh.marketplace.identity.internal.service.auth;

import com.trinhthanh.marketplace.identity.exception.IdentityErrorCode;
import com.trinhthanh.marketplace.identity.id.SessionId;
import com.trinhthanh.marketplace.identity.id.UserId;
import com.trinhthanh.marketplace.identity.internal.entity.User;
import com.trinhthanh.marketplace.identity.internal.repository.UserRepository;
import com.trinhthanh.marketplace.identity.internal.service.session.IssuedTokens;
import com.trinhthanh.marketplace.identity.internal.service.session.SessionService;
import com.trinhthanh.marketplace.identity.internal.service.verification.VerificationSendLimits;
import com.trinhthanh.marketplace.platform.api.RateLimitApi;
import com.trinhthanh.marketplace.shared.error.DomainException;
import java.util.Optional;
import java.util.UUID;
import org.jspecify.annotations.Nullable;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;

/**
 * Register, login, refresh and logout. This class is not transactional on purpose: the slow password hash runs outside
 * any transaction, and a failure (which throws) must not roll back what has to survive it, such as a lockout count or
 * the revocation after a reused refresh token. The transactions are in {@link AccountService} and
 * {@link SessionService}.
 */
@Service
public class AuthService {

    private final RateLimitApi rateLimits;
    private final UserRepository users;
    private final PasswordEncoder passwordEncoder;
    private final AccountService accounts;
    private final LoginAttemptService attempts;
    private final SessionService sessions;
    private final VerificationSendLimits sendLimits;
    private final String dummyHash;

    public AuthService(
            RateLimitApi rateLimits,
            UserRepository users,
            PasswordEncoder passwordEncoder,
            AccountService accounts,
            LoginAttemptService attempts,
            SessionService sessions,
            VerificationSendLimits sendLimits) {
        this.rateLimits = rateLimits;
        this.users = users;
        this.passwordEncoder = passwordEncoder;
        this.accounts = accounts;
        this.attempts = attempts;
        this.sessions = sessions;
        this.sendLimits = sendLimits;
        // A hash of nothing real, checked when the email is unknown so the answer takes as long as a wrong password.
        this.dummyHash = passwordEncoder.encode(UUID.randomUUID().toString());
    }

    /**
     * {@code email} must already be normalised (trimmed and in lower case). The Verification code sent at register
     * counts toward the per-IP send limit, checked before the account exists.
     */
    public IssuedTokens register(
            String email, String password, String displayName, @Nullable String userAgent, String clientIp) {
        rateLimits.check(AuthRateLimit.REGISTER_IP.configName(), clientIp);
        sendLimits.checkIp(clientIp);
        String hash = passwordEncoder.encode(password);
        try {
            return accounts.register(email, hash, displayName, userAgent);
        } catch (DataIntegrityViolationException e) {
            // Two registrations with one email raced past the existence check; the unique constraint decided.
            throw AccountService.emailTaken();
        }
    }

    /** {@code email} must already be normalised. */
    public IssuedTokens login(String email, String password, @Nullable String userAgent, String clientIp) {
        rateLimits.check(AuthRateLimit.LOGIN_IP.configName(), clientIp);
        rateLimits.check(AuthRateLimit.LOGIN_ACCOUNT.configName(), email);
        Optional<User> found = users.findByEmail(email);
        if (found.isEmpty()) {
            passwordEncoder.matches(password, dummyHash);
            throw invalidCredentials();
        }
        User user = found.get();
        String hash = user.getPasswordHash();
        if (hash == null) {
            // A Google-only User: answered exactly like an unknown email, so nobody learns how the account signs in.
            passwordEncoder.matches(password, dummyHash);
            throw invalidCredentials();
        }
        attempts.ensureNotLocked(user);
        if (!passwordEncoder.matches(password, hash)) {
            attempts.recordFailure(user.getId());
            throw invalidCredentials();
        }
        ensureNotSuspended(user);
        return accounts.signIn(new UserId(user.getId()), hash, user.roles(), userAgent);
    }

    /** Swaps a refresh token for new tokens. Any failure is 401 {@code IDENTITY_REFRESH_TOKEN_INVALID}. */
    public IssuedTokens refresh(@Nullable String refreshToken, String clientIp) {
        rateLimits.check(AuthRateLimit.REFRESH_IP.configName(), clientIp);
        if (refreshToken == null || refreshToken.isBlank()) {
            throw refreshTokenInvalid();
        }
        sessions.sessionOfToken(refreshToken)
                .ifPresent(sessionId -> rateLimits.check(
                        AuthRateLimit.REFRESH_SESSION.configName(),
                        sessionId.value().toString()));
        return sessions.rotate(refreshToken).orElseThrow(AuthService::refreshTokenInvalid);
    }

    public void logout(SessionId sessionId) {
        sessions.revoke(sessionId);
    }

    /** Checked after the password, so only someone who knows it learns the account is suspended. */
    public static void ensureNotSuspended(User user) {
        if (user.isSuspended()) {
            throw new DomainException(IdentityErrorCode.IDENTITY_ACCOUNT_SUSPENDED);
        }
    }

    /**
     * Locks the User's row for the rest of the transaction if the User is still active. A Suspension that committed
     * after the caller loaded the User is seen here, because the lock re-checks the status; one that has not
     * committed yet makes the lock wait, and the Suspension has already ended every Session by then.
     *
     * @throws DomainException {@code IDENTITY_ACCOUNT_SUSPENDED} (403)
     */
    public static void lockActive(UserRepository users, UUID userId) {
        if (users.lockIfActive(userId).isEmpty()) {
            throw new DomainException(IdentityErrorCode.IDENTITY_ACCOUNT_SUSPENDED);
        }
    }

    static DomainException invalidCredentials() {
        return new DomainException(IdentityErrorCode.IDENTITY_INVALID_CREDENTIALS);
    }

    static DomainException refreshTokenInvalid() {
        return new DomainException(IdentityErrorCode.IDENTITY_REFRESH_TOKEN_INVALID);
    }
}
