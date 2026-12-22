package com.trinhthanh.marketplace.identity.internal.service.reset;

import com.trinhthanh.marketplace.identity.internal.service.OpaqueTokens;
import com.trinhthanh.marketplace.identity.internal.service.auth.AuthRateLimit;
import com.trinhthanh.marketplace.platform.api.IdempotencyApi;
import com.trinhthanh.marketplace.platform.api.IdempotentRequest;
import com.trinhthanh.marketplace.platform.api.NamedLimitApi;
import com.trinhthanh.marketplace.platform.api.RateLimitApi;
import java.util.function.Supplier;
import org.jspecify.annotations.Nullable;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.support.TransactionTemplate;

/**
 * Password reset as the caller sees it: a signed-out User asks for a Reset link, then sets a new password with it. Not
 * transactional: hashing a password is slow and must not hold a connection. The transactions are in
 * {@link PasswordResetTokenService}.
 */
@Service
public class PasswordResetService {

    private final NamedLimitApi requestIp;
    private final NamedLimitApi requestAccount;
    private final NamedLimitApi submitIp;
    private final PasswordResetTokenService tokens;
    private final PasswordEncoder passwordEncoder;
    private final IdempotencyApi idempotency;
    private final TransactionTemplate tx;

    public PasswordResetService(
            RateLimitApi rateLimits,
            PasswordResetTokenService tokens,
            PasswordEncoder passwordEncoder,
            IdempotencyApi idempotency,
            TransactionTemplate tx) {
        this.requestIp = rateLimits.limit(AuthRateLimit.PASSWORD_RESET_IP.configName());
        this.requestAccount = rateLimits.limit(AuthRateLimit.PASSWORD_RESET_ACCOUNT.configName());
        this.submitIp = rateLimits.limit(AuthRateLimit.PASSWORD_RESET_SUBMIT_IP.configName());
        this.tokens = tokens;
        this.passwordEncoder = passwordEncoder;
        this.idempotency = idempotency;
        this.tx = tx;
    }

    /**
     * With a key, a retry returns the first result and does nothing: no second token, no second email. The endpoint is
     * anonymous, so the key is scoped by the operation alone. The request is compared by its normalised email, so
     * another spelling of the address is the same request.
     */
    public void request(String email, String clientIp, @Nullable IdempotentRequest key) {
        if (key == null) {
            request(email, clientIp);
            return;
        }
        once("password-reset/request", new IdempotentRequest(key.key(), OpaqueTokens.hash(email)), () -> {
            request(email, clientIp);
            return Boolean.TRUE;
        });
    }

    /**
     * With a key, a retry returns the first result and does not consume a newer link or revoke a later Session. The
     * password is hashed inside the transaction here, which the unkeyed path avoids; a replay skips the hash.
     */
    public void reset(String token, String newPassword, String clientIp, @Nullable IdempotentRequest key) {
        if (key == null) {
            reset(token, newPassword, clientIp);
            return;
        }
        once("password-reset", key, () -> {
            reset(token, newPassword, clientIp);
            return Boolean.TRUE;
        });
    }

    private void once(String operation, IdempotentRequest key, Supplier<Boolean> work) {
        tx.executeWithoutResult(
                status -> idempotency.execute(IdempotencyApi.scope(null, operation), key, Boolean.class, work));
    }

    /**
     * Sends a Reset link to the email if it is registered. The limits count the request whether or not the email
     * exists, and the caller sees no difference. {@code email} must already be normalised.
     */
    public void request(String email, String clientIp) {
        requestIp.take(clientIp);
        requestAccount.take(email);
        tokens.issueFor(email);
    }

    /** Sets the new password with the token from a Reset link. The caller then signs in themselves. */
    public void reset(String token, String newPassword, String clientIp) {
        submitIp.take(clientIp);
        tokens.complete(token, passwordEncoder.encode(newPassword));
    }
}
