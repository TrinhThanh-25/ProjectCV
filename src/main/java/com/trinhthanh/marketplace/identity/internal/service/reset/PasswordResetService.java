package com.trinhthanh.marketplace.identity.internal.service.reset;

import com.trinhthanh.marketplace.identity.internal.service.auth.AuthRateLimit;
import com.trinhthanh.marketplace.platform.api.RateLimitApi;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;

/**
 * Password reset as the caller sees it: a signed-out User asks for a Reset link, then sets a new password with it. Not
 * transactional: hashing a password is slow and must not hold a connection. The transactions are in
 * {@link PasswordResetTokenService}.
 */
@Service
public class PasswordResetService {

    private final RateLimitApi rateLimits;
    private final PasswordResetTokenService tokens;
    private final PasswordEncoder passwordEncoder;

    public PasswordResetService(
            RateLimitApi rateLimits, PasswordResetTokenService tokens, PasswordEncoder passwordEncoder) {
        this.rateLimits = rateLimits;
        this.tokens = tokens;
        this.passwordEncoder = passwordEncoder;
    }

    /**
     * Sends a Reset link to the email if it is registered. The limits count the request whether or not the email
     * exists, and the caller sees no difference. {@code email} must already be normalised.
     */
    public void request(String email, String clientIp) {
        rateLimits.check(AuthRateLimit.PASSWORD_RESET_IP.configName(), clientIp);
        rateLimits.check(AuthRateLimit.PASSWORD_RESET_ACCOUNT.configName(), email);
        tokens.issueFor(email);
    }

    /** Sets the new password with the token from a Reset link. The caller then signs in themselves. */
    public void reset(String token, String newPassword, String clientIp) {
        rateLimits.check(AuthRateLimit.PASSWORD_RESET_SUBMIT_IP.configName(), clientIp);
        tokens.complete(token, passwordEncoder.encode(newPassword));
    }
}
